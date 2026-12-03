package br.com.detetivesql.config;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import org.postgresql.Driver;

/**
 * Prepara um banco na nuvem, como o do Neon, para o jogo. Com o endereço de
 * administrador do banco na variável DATABASE_URL (a "connection string" que o
 * Neon mostra), cria os usuários e os dois bancos do jogo, ou acerta as senhas
 * e as regras deles, e devolve os endereços das três conexões da aplicação.
 *
 * <p>Roda no main, antes de a aplicação subir, a cada subida, e pode rodar de
 * novo quantas vezes for preciso: o que já existe só é conferido. Sem
 * DATABASE_URL (no computador, com o Docker, e nos testes), não faz nada.
 *
 * <p>É o mesmo que o docker/postgres/01-criar-bancos.sh faz no Docker, mas sem
 * precisar de superusuário, que o Neon não dá. Por isso o SQL do jogador usa
 * um usuário por conexão (veja {@link UmUsuarioPorConexao}): é o que impede um
 * jogador de ver ou derrubar a consulta do outro. As regras que só um
 * superusuário pode pôr (track_activities, lc_messages, temp_file_limit e o
 * REVOKE do pg_terminate_backend) entram só se o endereço for de um
 * superusuário.
 */
public final class BancoNaNuvem {

    static final String SISTEMA = "detetive_sistema";
    static final String CASO = "detetive_caso";
    static final String JOGADOR = "detetive_jogador";
    static final int USUARIOS_DO_JOGADOR = 8;

    private BancoNaNuvem() {
    }

    /**
     * Prepara o banco, se DATABASE_URL estiver definida, e devolve as
     * variáveis que a aplicação precisa e que ainda não estão no ambiente:
     * SISTEMA_DB_URL, CASO_DB_URL, JOGADOR_DB_URL e JOGADOR_DB_USUARIOS.
     */
    public static Map<String, String> preparar(Map<String, String> ambiente) {
        String endereco = ambiente.get("DATABASE_URL");
        if (endereco == null || endereco.isBlank()) {
            // No Render (que define RENDER), sem o endereço do Neon o jogo procuraria o banco
            // no próprio servidor, e o erro de "localhost" não diria o que fazer
            if (ambiente.containsKey("RENDER") && !ambiente.containsKey("SISTEMA_DB_URL")) {
                throw new IllegalStateException("Falta o DATABASE_URL. No Render, abra o serviço detetive-sql, "
                        + "vá em Environment e cole o endereço copiado do Neon (veja docs/PUBLICAR.md).");
            }
            return Map.of();
        }
        Endereco admin = Endereco.ler(endereco);
        String senhaDoSistema = exigir(ambiente, "SISTEMA_DB_PASSWORD");
        String senhaDoCaso = exigir(ambiente, "CASO_DB_PASSWORD");
        String senhaDoJogador = exigir(ambiente, "JOGADOR_DB_PASSWORD");
        int usuarios = usuariosDoJogador(ambiente);

        System.out.println("Preparando o banco em " + admin.servidor() + " com o usuário " + admin.usuario() + "...");
        try (Connection conexao = admin.conectar(admin.banco())) {
            boolean superusuario = new Preparacao(conexao).preparar(senhaDoSistema, senhaDoCaso, senhaDoJogador, usuarios);
            if (superusuario) {
                try (Connection noCaso = admin.conectar(CASO); Statement comando = noCaso.createStatement()) {
                    // Nem derrubar a conexão de outro jogador (o mesmo do 01-criar-bancos.sh)
                    comando.execute("REVOKE EXECUTE ON FUNCTION pg_terminate_backend(integer, bigint), "
                            + "pg_cancel_backend(integer) FROM PUBLIC");
                }
            }
        }
        catch (SQLException erro) {
            throw new IllegalStateException("Não deu para preparar o banco de DATABASE_URL (" + admin.servidor()
                    + "): " + erro.getMessage() + " Confira o endereço copiado do Neon.", erro);
        }
        System.out.println("Banco pronto: " + SISTEMA + " e " + CASO + ", com " + usuarios + " usuários do jogador.");

        Map<String, String> variaveis = new LinkedHashMap<>();
        variaveis.put("SISTEMA_DB_URL", admin.jdbc(SISTEMA));
        variaveis.put("CASO_DB_URL", admin.jdbc(CASO));
        variaveis.put("JOGADOR_DB_URL", admin.jdbc(CASO));
        variaveis.put("JOGADOR_DB_USUARIOS", Integer.toString(usuarios));
        variaveis.keySet().removeIf(ambiente::containsKey);
        return variaveis;
    }

    private static String exigir(Map<String, String> ambiente, String variavel) {
        String valor = ambiente.get(variavel);
        if (valor == null || valor.isBlank()) {
            throw new IllegalStateException("Falta a variável " + variavel + ". No Render, ela vem do render.yaml, "
                    + "que gera uma senha sozinho: confira a aba Environment do serviço.");
        }
        return valor;
    }

    /** Na nuvem são sempre vários usuários, um por conexão: 8 se nada for dito. */
    private static int usuariosDoJogador(Map<String, String> ambiente) {
        String valor = ambiente.get("JOGADOR_DB_USUARIOS");
        int usuarios = valor == null || valor.isBlank() ? USUARIOS_DO_JOGADOR : Integer.parseInt(valor.strip());
        if (usuarios < 2) {
            throw new IllegalStateException("Com DATABASE_URL, JOGADOR_DB_USUARIOS precisa ser 2 ou mais (o normal é "
                    + USUARIOS_DO_JOGADOR + "): é um usuário por conexão que separa um jogador do outro.");
        }
        return usuarios;
    }

    /** Os passos, todos com a mesma conexão de administrador. */
    private record Preparacao(Connection conexao) {

        /** Devolve se o administrador é superusuário. */
        boolean preparar(String senhaDoSistema, String senhaDoCaso, String senhaDoJogador, int usuarios) throws SQLException {
            exigirVersao();
            boolean superusuario = consultar("SELECT rolsuper FROM pg_roles WHERE rolname = current_user");
            exigirJogadoresSemPoderes();

            // Os donos dos dois bancos
            usuario(SISTEMA, senhaDoSistema);
            usuario(CASO, senhaDoCaso);

            // O grupo do jogador, que recebe nas migrações a leitura das tabelas dos casos.
            // Ninguém entra com ele: cada conexão entra com um dos membros, abaixo. A senha
            // sorteada nunca é usada; ela existe porque o Neon pede senha em todo usuário.
            if (!existe("SELECT 1 FROM pg_roles WHERE rolname = ?", JOGADOR)) {
                executar("CREATE ROLE %I NOLOGIN PASSWORD %L", JOGADOR, senhaSorteada());
            }
            for (int numero = 1; numero <= usuarios; numero++) {
                String membro = JOGADOR + "_" + numero;
                usuario(membro, senhaDoJogador);
                executar("GRANT %I TO %I", JOGADOR, membro);
                regrasDoJogador(membro, superusuario);
            }
            exigirJogadoresSemPoderes();

            // Sem superusuário, o administrador precisa ser membro dos donos para criar
            // os bancos em nome deles e acertar as permissões como dono (SET ROLE)
            if (!superusuario) {
                executar("GRANT %I, %I TO CURRENT_USER", SISTEMA, CASO);
            }
            banco(SISTEMA);
            banco(CASO);

            // Cada banco só aceita o próprio dono e quem receber permissão
            // (o jogador só entra no do caso), como no 01-criar-bancos.sh
            comoDono(SISTEMA, "REVOKE ALL ON DATABASE %I FROM PUBLIC", SISTEMA);
            comoDono(CASO, "REVOKE ALL ON DATABASE %I FROM PUBLIC", CASO);
            comoDono(CASO, "GRANT CONNECT ON DATABASE %I TO %I", CASO, JOGADOR);
            return superusuario;
        }

        /** As regras de cada usuário do jogador, as mesmas do 01-criar-bancos.sh. */
        private void regrasDoJogador(String usuario, boolean superusuario) throws SQLException {
            executar("ALTER ROLE %I CONNECTION LIMIT 2", usuario);
            // Mesmo que alguma permissão escape, toda transação dele é somente leitura
            executar("ALTER ROLE %I SET default_transaction_read_only = on", usuario);
            // Limites no próprio banco, além dos que a aplicação já põe
            executar("ALTER ROLE %I SET statement_timeout = %L", usuario, "5s");
            executar("ALTER ROLE %I SET idle_in_transaction_session_timeout = %L", usuario, "10s");
            if (superusuario) {
                executar("ALTER ROLE %I SET track_activities = off", usuario);
                executar("ALTER ROLE %I SET lc_messages = %L", usuario, "C");
                executar("ALTER ROLE %I SET temp_file_limit = %L", usuario, "50MB");
            }
        }

        /** Cria o usuário com a senha, ou acerta a senha de quem já existe. */
        private void usuario(String nome, String senha) throws SQLException {
            if (!existe("SELECT 1 FROM pg_roles WHERE rolname = ?", nome)) {
                executar("CREATE ROLE %I LOGIN PASSWORD %L", nome, senha);
                return;
            }
            try {
                executar("ALTER ROLE %I LOGIN PASSWORD %L", nome, senha);
            }
            catch (SQLException semPermissao) {
                if (!"42501".equals(semPermissao.getSQLState())) {
                    throw semPermissao;
                }
                throw new SQLException("O usuário " + nome + " já existia, criado fora do jogo (pelo painel do Neon?), "
                        + "e o administrador não pode mudá-lo. Apague esse usuário no Neon e suba o jogo de novo: "
                        + "ele o cria do jeito certo.", semPermissao);
            }
        }

        /** Cria o banco, com o dono certo; se ele já existe com outro dono, passa para o dono certo. */
        private void banco(String nome) throws SQLException {
            if (!existe("SELECT 1 FROM pg_database WHERE datname = ?", nome)) {
                executar("CREATE DATABASE %I OWNER %I", nome, nome);
            }
            else if (!existe("SELECT 1 FROM pg_database WHERE datname = ? AND pg_get_userbyid(datdba) = ?", nome, nome)) {
                executar("ALTER DATABASE %I OWNER TO %I", nome, nome);
            }
        }

        /**
         * Um usuário do jogador criado pelo painel do Neon ganha poderes de
         * administrador (neon_superuser). Aqui ele só pode ser membro do grupo.
         */
        private void exigirJogadoresSemPoderes() throws SQLException {
            List<String> comPoderes = new ArrayList<>();
            try (PreparedStatement consulta = conexao.prepareStatement("""
                    SELECT r.rolname FROM pg_roles r
                    WHERE (r.rolname = ? OR r.rolname ~ ('^' || ? || '_[0-9]+$'))
                      AND (r.rolsuper OR r.rolcreaterole OR r.rolcreatedb OR r.rolreplication OR r.rolbypassrls
                           OR EXISTS (SELECT 1 FROM pg_auth_members m
                                      WHERE m.member = r.oid AND pg_get_userbyid(m.roleid) <> ?))
                    ORDER BY r.rolname
                    """)) {
                consulta.setString(1, JOGADOR);
                consulta.setString(2, JOGADOR);
                consulta.setString(3, JOGADOR);
                try (ResultSet linhas = consulta.executeQuery()) {
                    while (linhas.next()) {
                        comPoderes.add(linhas.getString(1));
                    }
                }
            }
            if (!comPoderes.isEmpty()) {
                throw new SQLException("Os usuários " + comPoderes + " têm permissões demais para rodar o SQL dos "
                        + "jogadores (foram criados pelo painel do Neon?). Apague esses usuários no Neon e suba o jogo "
                        + "de novo: ele os cria do jeito certo.");
            }
        }

        private void exigirVersao() throws SQLException {
            try (Statement comando = conexao.createStatement();
                    ResultSet linha = comando.executeQuery("SELECT current_setting('server_version_num')::int")) {
                linha.next();
                if (linha.getInt(1) < 150000) {
                    throw new SQLException("O jogo precisa do PostgreSQL 15 ou mais novo (no Neon, escolha a versão "
                            + "mais nova ao criar o projeto).");
                }
            }
        }

        /** Roda o comando como o dono do banco, para que fique registrado em nome dele. */
        private void comoDono(String dono, String modelo, String... nomes) throws SQLException {
            executar("SET ROLE %I", dono);
            try {
                executar(modelo, nomes);
            }
            finally {
                try (Statement comando = conexao.createStatement()) {
                    comando.execute("RESET ROLE");
                }
            }
        }

        /**
         * Monta o comando com o format() do próprio PostgreSQL (%I para nomes,
         * %L para textos, como as senhas), que põe as aspas do jeito certo, e
         * roda. Comandos como CREATE ROLE não aceitam parâmetros (?).
         */
        private void executar(String modelo, String... valores) throws SQLException {
            String comando;
            try (PreparedStatement montagem = conexao.prepareStatement(
                    "SELECT format(?" + ", ?".repeat(valores.length) + ")")) {
                montagem.setString(1, modelo);
                for (int i = 0; i < valores.length; i++) {
                    montagem.setString(i + 2, valores[i]);
                }
                try (ResultSet linha = montagem.executeQuery()) {
                    linha.next();
                    comando = linha.getString(1);
                }
            }
            try (Statement execucao = conexao.createStatement()) {
                execucao.execute(comando);
            }
        }

        private boolean existe(String consulta, String... parametros) throws SQLException {
            try (PreparedStatement comando = conexao.prepareStatement(consulta)) {
                for (int i = 0; i < parametros.length; i++) {
                    comando.setString(i + 1, parametros[i]);
                }
                try (ResultSet linha = comando.executeQuery()) {
                    return linha.next();
                }
            }
        }

        private static String senhaSorteada() {
            byte[] bytes = new byte[32];
            new SecureRandom().nextBytes(bytes);
            return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        }

        private boolean consultar(String consulta) throws SQLException {
            try (Statement comando = conexao.createStatement(); ResultSet linha = comando.executeQuery(consulta)) {
                return linha.next() && linha.getBoolean(1);
            }
        }
    }

    /**
     * O endereço do banco como o Neon mostra: postgresql://usuario:senha@servidor/banco?sslmode=require.
     * Também aceita postgres:// e o formato do Java (jdbc:postgresql://servidor/banco?user=...&password=...).
     */
    record Endereco(String servidor, int porta, String banco, String usuario, String senha, String sslmode) {

        static Endereco ler(String endereco) {
            String texto = endereco.strip();
            if (texto.startsWith("jdbc:")) {
                texto = texto.substring("jdbc:".length());
            }
            URI uri;
            try {
                uri = URI.create(texto);
            }
            catch (IllegalArgumentException erro) {
                throw invalido();
            }
            if (!"postgresql".equals(uri.getScheme()) && !"postgres".equals(uri.getScheme()) || uri.getHost() == null) {
                throw invalido();
            }
            Map<String, String> parametros = parametros(uri.getRawQuery());
            String usuario = parametros.get("user");
            String senha = parametros.get("password");
            if (uri.getRawUserInfo() != null) {
                String[] partes = uri.getRawUserInfo().split(":", 2);
                usuario = decodificar(partes[0]);
                senha = partes.length > 1 ? decodificar(partes[1]) : senha;
            }
            if (usuario == null || senha == null) {
                throw new IllegalStateException("O DATABASE_URL precisa ter o usuário e a senha, como o Neon mostra: "
                        + "postgresql://usuario:senha@servidor/banco?sslmode=require");
            }
            String banco = uri.getPath() == null || uri.getPath().length() <= 1 ? "postgres" : uri.getPath().substring(1);
            // No Neon, o servidor com -pooler passa por um repartidor de conexões, que não
            // guarda as configurações da conexão entre uma transação e outra: o jogo usa a
            // conexão direta, o mesmo servidor sem o -pooler
            String servidor = uri.getHost().replaceFirst("^([^.]+)-pooler\\.", "$1.");
            return new Endereco(servidor, uri.getPort() > 0 ? uri.getPort() : 5432, banco, usuario, senha,
                    parametros.get("sslmode"));
        }

        /** O endereço JDBC de um banco neste servidor, sem usuário nem senha. */
        String jdbc(String outroBanco) {
            return "jdbc:postgresql://" + servidor + ":" + porta + "/" + outroBanco
                    + (sslmode == null ? "" : "?sslmode=" + sslmode);
        }

        Connection conectar(String qualBanco) throws SQLException {
            Properties propriedades = new Properties();
            propriedades.setProperty("user", usuario);
            propriedades.setProperty("password", senha);
            propriedades.setProperty("ApplicationName", "detetive-sql (preparação do banco)");
            return new Driver().connect(jdbc(qualBanco), propriedades);
        }

        /** Sem a senha, para os logs. */
        @Override
        public String toString() {
            return usuario + "@" + servidor + ":" + porta + "/" + banco;
        }

        private static Map<String, String> parametros(String consulta) {
            Map<String, String> parametros = new LinkedHashMap<>();
            if (consulta != null) {
                for (String parametro : consulta.split("&")) {
                    String[] chaveEValor = parametro.split("=", 2);
                    if (chaveEValor.length == 2) {
                        parametros.put(decodificar(chaveEValor[0]), decodificar(chaveEValor[1]));
                    }
                }
            }
            return parametros;
        }

        /** %40 vira @ e assim por diante; o + fica como +, porque aqui não é formulário. */
        private static String decodificar(String texto) {
            return URLDecoder.decode(texto.replace("+", "%2B"), StandardCharsets.UTF_8);
        }

        private static IllegalStateException invalido() {
            return new IllegalStateException("O DATABASE_URL não é um endereço do PostgreSQL. Copie no Neon o "
                    + "endereço que começa com postgresql://");
        }
    }
}
