package br.com.detetivesql.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLTransientConnectionException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import br.com.detetivesql.config.BancoNaNuvem.Endereco;
import org.junit.jupiter.api.Test;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * A preparação do banco na nuvem num PostgreSQL de verdade, com um
 * administrador como o do Neon: ele cria usuários e bancos, mas não é
 * superusuário. Aqui também está a prova de que, sem superusuário, um usuário
 * por conexão impede um jogador de ver ou derrubar a consulta do outro.
 */
class BancoNaNuvemTests {

    static final String SENHA_DO_DONO = "senha-do-dono-como-no-neon";
    static final String SENHA_SISTEMA = "senha-do-sistema-na-nuvem";
    static final String SENHA_CASO = "senha-do-caso-na-nuvem";
    static final String SENHA_JOGADOR = "senha-do-jogador-na-nuvem";

    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18-alpine");

    static {
        postgres.start();
        comoSuperusuario("CREATE ROLE dono LOGIN CREATEROLE CREATEDB PASSWORD '" + SENHA_DO_DONO + "'");
        BancoNaNuvem.preparar(ambiente());
    }

    /** As variáveis do Render: o endereço do dono, como o Neon mostra, e as senhas geradas. */
    static Map<String, String> ambiente() {
        Map<String, String> ambiente = new HashMap<>();
        ambiente.put("DATABASE_URL", "postgresql://dono:" + SENHA_DO_DONO + "@" + postgres.getHost() + ":"
                + postgres.getMappedPort(5432) + "/" + postgres.getDatabaseName());
        ambiente.put("SISTEMA_DB_PASSWORD", SENHA_SISTEMA);
        ambiente.put("CASO_DB_PASSWORD", SENHA_CASO);
        ambiente.put("JOGADOR_DB_PASSWORD", SENHA_JOGADOR);
        return ambiente;
    }

    // ------------------------------------------------------------ preparação

    @Test
    void devolveOsEnderecosDasConexoesQueFaltamNoAmbiente() {
        Map<String, String> variaveis = BancoNaNuvem.preparar(ambiente());
        assertThat(variaveis)
                .containsEntry("SISTEMA_DB_URL", url("detetive_sistema"))
                .containsEntry("CASO_DB_URL", url("detetive_caso"))
                .containsEntry("JOGADOR_DB_URL", url("detetive_caso"))
                .containsEntry("JOGADOR_DB_USUARIOS", "8")
                .hasSize(4);

        Map<String, String> comUmaJaDefinida = ambiente();
        comUmaJaDefinida.put("SISTEMA_DB_URL", "jdbc:postgresql://outro-servidor/detetive_sistema");
        assertThat(BancoNaNuvem.preparar(comUmaJaDefinida)).doesNotContainKey("SISTEMA_DB_URL").hasSize(3);
    }

    @Test
    void semDatabaseUrlNaoFazNada() {
        assertThat(BancoNaNuvem.preparar(Map.of("SISTEMA_DB_PASSWORD", "qualquer"))).isEmpty();
    }

    @Test
    void noRenderSemDatabaseUrlDizOQueFazer() {
        assertThatIllegalStateException().isThrownBy(() -> BancoNaNuvem.preparar(Map.of("RENDER", "true")))
                .withMessageContaining("Falta o DATABASE_URL")
                .withMessageContaining("Environment");
        assertThatIllegalStateException()
                .isThrownBy(() -> BancoNaNuvem.preparar(Map.of("RENDER", "true", "DATABASE_URL", " ")))
                .withMessageContaining("Falta o DATABASE_URL");
        // Quem aponta o jogo para outro banco com as variáveis de sempre continua podendo
        assertThat(BancoNaNuvem.preparar(Map.of("RENDER", "true",
                "SISTEMA_DB_URL", "jdbc:postgresql://outro-servidor/detetive_sistema"))).isEmpty();
    }

    @Test
    void criaOsBancosComOsDonosCertos() {
        assertThat(comoSuperusuario("""
                SELECT datname || ' de ' || pg_get_userbyid(datdba) FROM pg_database
                WHERE datname LIKE 'detetive%' ORDER BY datname
                """)).containsExactly("detetive_caso de detetive_caso", "detetive_sistema de detetive_sistema");
    }

    @Test
    void criaOitoUsuariosDoJogadorSemPoderesESoMembrosDoGrupo() {
        assertThat(comoSuperusuario("""
                SELECT r.rolname || ' ' || r.rolcanlogin || ' ' || r.rolconnlimit || ' '
                       || coalesce((SELECT string_agg(pg_get_userbyid(m.roleid), ',') FROM pg_auth_members m
                                    WHERE m.member = r.oid), '-')
                FROM pg_roles r
                WHERE r.rolname LIKE 'detetive_jogador%'
                  AND NOT (r.rolsuper OR r.rolcreaterole OR r.rolcreatedb OR r.rolreplication OR r.rolbypassrls)
                ORDER BY r.rolname
                """)).containsExactly(
                        "detetive_jogador false -1 -",
                        "detetive_jogador_1 true 2 detetive_jogador",
                        "detetive_jogador_2 true 2 detetive_jogador",
                        "detetive_jogador_3 true 2 detetive_jogador",
                        "detetive_jogador_4 true 2 detetive_jogador",
                        "detetive_jogador_5 true 2 detetive_jogador",
                        "detetive_jogador_6 true 2 detetive_jogador",
                        "detetive_jogador_7 true 2 detetive_jogador",
                        "detetive_jogador_8 true 2 detetive_jogador");
    }

    @Test
    void cadaUsuarioDoJogadorTemAsRegrasQueNaoPrecisamDeSuperusuario() {
        assertThat(comoSuperusuario("""
                SELECT array_to_string(rolconfig, ' ') FROM pg_roles
                WHERE rolname ~ '^detetive_jogador_[0-9]+$' GROUP BY 1
                """)).containsExactly(
                        "default_transaction_read_only=on statement_timeout=5s idle_in_transaction_session_timeout=10s");
    }

    @Test
    void prepararDeNovoDeixaTudoComoEstava() {
        List<String> antes = retratoDosUsuariosEBancos();
        BancoNaNuvem.preparar(ambiente());
        BancoNaNuvem.preparar(ambiente());
        assertThat(retratoDosUsuariosEBancos()).isEqualTo(antes);
    }

    @Test
    void senhaNovaNoAmbienteValeNoBanco() throws SQLException {
        Map<String, String> comSenhaNova = ambiente();
        comSenhaNova.put("CASO_DB_PASSWORD", "outra-senha-do-caso-na-nuvem");
        try {
            BancoNaNuvem.preparar(comSenhaNova);
            try (Connection conexao = DriverManager.getConnection(url("detetive_caso"), "detetive_caso",
                    "outra-senha-do-caso-na-nuvem")) {
                assertThat(conexao.isValid(2)).isTrue();
            }
            assertThatExceptionOfType(SQLException.class).isThrownBy(
                    () -> DriverManager.getConnection(url("detetive_caso"), "detetive_caso", SENHA_CASO).close());
        }
        finally {
            BancoNaNuvem.preparar(ambiente());
        }
    }

    @Test
    void cadaUsuarioSoEntraNoBancoQueEhDele() throws SQLException {
        assertThatExceptionOfType(SQLException.class)
                .isThrownBy(() -> DriverManager.getConnection(url("detetive_sistema"), "detetive_jogador_3", SENHA_JOGADOR))
                .withMessageContaining("permission denied");
        assertThatExceptionOfType(SQLException.class)
                .isThrownBy(() -> DriverManager.getConnection(url("detetive_sistema"), "detetive_caso", SENHA_CASO))
                .withMessageContaining("permission denied");
        assertThatExceptionOfType(SQLException.class)
                .isThrownBy(() -> DriverManager.getConnection(url("detetive_caso"), "detetive_sistema", SENHA_SISTEMA))
                .withMessageContaining("permission denied");
        try (Connection conexao = DriverManager.getConnection(url("detetive_caso"), "detetive_jogador_3", SENHA_JOGADOR)) {
            assertThat(conexao.isValid(2)).isTrue();
        }
    }

    @Test
    void usuarioDoJogadorComPoderesDeAdministradorEhRecusado() {
        // Como um usuário criado pelo painel do Neon, que ganha o neon_superuser
        comoSuperusuario("CREATE ROLE detetive_jogador_9 LOGIN CREATEDB PASSWORD '" + SENHA_JOGADOR + "'");
        try {
            Map<String, String> comNove = ambiente();
            comNove.put("JOGADOR_DB_USUARIOS", "9");
            assertThatIllegalStateException().isThrownBy(() -> BancoNaNuvem.preparar(comNove))
                    .withMessageContaining("detetive_jogador_9")
                    .withMessageContaining("permissões demais");
        }
        finally {
            comoSuperusuario("DROP ROLE detetive_jogador_9");
        }
    }

    @Test
    void naNuvemOJogadorPrecisaDeMaisDeUmUsuario() {
        Map<String, String> comUm = ambiente();
        comUm.put("JOGADOR_DB_USUARIOS", "1");
        assertThatIllegalStateException().isThrownBy(() -> BancoNaNuvem.preparar(comUm))
                .withMessageContaining("JOGADOR_DB_USUARIOS precisa ser 2 ou mais");
    }

    @Test
    void faltaDeSenhaEEnderecoErradoDizemOQueFazer() {
        Map<String, String> semSenha = ambiente();
        semSenha.remove("JOGADOR_DB_PASSWORD");
        assertThatIllegalStateException().isThrownBy(() -> BancoNaNuvem.preparar(semSenha))
                .withMessageContaining("Falta a variável JOGADOR_DB_PASSWORD");

        Map<String, String> senhaErrada = ambiente();
        senhaErrada.put("DATABASE_URL", senhaErrada.get("DATABASE_URL").replace(SENHA_DO_DONO, "senha-errada"));
        assertThatIllegalStateException().isThrownBy(() -> BancoNaNuvem.preparar(senhaErrada))
                .withMessageContaining("Não deu para preparar o banco")
                .withMessageNotContaining("senha-errada");
    }

    // --------------------------------------- um usuário por conexão, sem superusuário

    @Test
    void semSuperusuarioOBancoSozinhoNaoProtegeOsJogadores() {
        // Aqui não há REVOKE nem track_activities = off: a proteção é só um usuário por conexão
        assertThat(comoSuperusuario("""
                SELECT has_function_privilege('detetive_jogador_1', 'pg_terminate_backend(integer, bigint)', 'EXECUTE')::text
                """)).containsExactly("true");
        assertThat(comoSuperusuario("""
                SELECT count(*)::text FROM pg_roles, unnest(rolconfig) AS regra
                WHERE rolname LIKE 'detetive_jogador%' AND regra LIKE 'track_activities%'
                """)).containsExactly("0");
    }

    @Test
    void umaConexaoDoJogadorNaoVeNemDerrubaAConsultaDeOutra() throws Exception {
        UmUsuarioPorConexao conexoes = new UmUsuarioPorConexao(url("detetive_caso"), "detetive_jogador", SENHA_JOGADOR, 8,
                Properties::new);
        try (Connection primeira = conexoes.getConnection(); Connection segunda = conexoes.getConnection()) {
            int pidDaPrimeira = valor(primeira, "SELECT pg_backend_pid()");
            CompletableFuture<String> demorada = CompletableFuture.supplyAsync(() -> {
                try (Statement comando = primeira.createStatement();
                        ResultSet linha = comando.executeQuery("SELECT 'segredo da fase 4' FROM pg_sleep(2)")) {
                    linha.next();
                    return linha.getString(1);
                }
                catch (SQLException erro) {
                    return "caiu: " + erro.getMessage();
                }
            });
            esperarAteRodar(pidDaPrimeira);

            try (Statement comando = segunda.createStatement()) {
                // A segunda vê que a primeira existe, mas não o que ela está consultando
                try (ResultSet linha = comando.executeQuery(
                        "SELECT query FROM pg_stat_activity WHERE pid = " + pidDaPrimeira)) {
                    linha.next();
                    assertThat(linha.getString(1)).isEqualTo("<insufficient privilege>");
                }
                // E não consegue derrubá-la nem cancelar a consulta dela
                for (String derrubar : List.of("pg_terminate_backend", "pg_cancel_backend")) {
                    assertThatExceptionOfType(SQLException.class)
                            .isThrownBy(() -> comando.execute("SELECT " + derrubar + "(" + pidDaPrimeira + ")"))
                            .satisfies(erro -> assertThat(erro.getSQLState()).isEqualTo("42501"));
                }
            }
            assertThat(demorada.get(10, TimeUnit.SECONDS)).isEqualTo("segredo da fase 4");
        }
    }

    @Test
    void duasConexoesAbertasNuncaUsamOMesmoUsuario() throws SQLException {
        UmUsuarioPorConexao conexoes = new UmUsuarioPorConexao(url("detetive_caso"), "detetive_jogador", SENHA_JOGADOR, 3,
                Properties::new);
        List<Connection> abertas = new ArrayList<>();
        try {
            Set<String> usuarios = new HashSet<>();
            for (int vez = 0; vez < 3; vez++) {
                abertas.add(conexoes.getConnection());
                usuarios.add(texto(abertas.getLast(), "SELECT current_user"));
            }
            assertThat(usuarios).containsExactlyInAnyOrder("detetive_jogador_1", "detetive_jogador_2", "detetive_jogador_3");
            assertThat(conexoes.livres()).isZero();
            assertThatExceptionOfType(SQLTransientConnectionException.class).isThrownBy(conexoes::getConnection);

            // Fechar devolve o usuário, uma vez só, mesmo fechando de novo
            String devolvido = texto(abertas.getFirst(), "SELECT current_user");
            abertas.getFirst().close();
            abertas.getFirst().close();
            assertThat(conexoes.livres()).isEqualTo(1);
            abertas.set(0, conexoes.getConnection());
            assertThat(texto(abertas.getFirst(), "SELECT current_user")).isEqualTo(devolvido);
        }
        finally {
            for (Connection conexao : abertas) {
                conexao.close();
            }
        }
        assertThat(conexoes.livres()).isEqualTo(3);
    }

    @Test
    void senhaErradaDevolveOUsuarioParaAFila() {
        UmUsuarioPorConexao conexoes = new UmUsuarioPorConexao(url("detetive_caso"), "detetive_jogador", "senha-errada", 2,
                Properties::new);
        assertThatExceptionOfType(SQLException.class).isThrownBy(conexoes::getConnection);
        assertThat(conexoes.livres()).isEqualTo(2);
    }

    // ------------------------------------------------------------ endereço

    @Test
    void leOEnderecoComoONeonMostra() {
        Endereco endereco = Endereco.ler("postgresql://neondb_owner:npg_Ab12Cd34@ep-cool-name-123456-pooler"
                + ".us-east-1.aws.neon.tech/neondb?sslmode=require&channel_binding=require");
        assertThat(endereco.servidor()).isEqualTo("ep-cool-name-123456.us-east-1.aws.neon.tech");
        assertThat(endereco.porta()).isEqualTo(5432);
        assertThat(endereco.banco()).isEqualTo("neondb");
        assertThat(endereco.usuario()).isEqualTo("neondb_owner");
        assertThat(endereco.senha()).isEqualTo("npg_Ab12Cd34");
        assertThat(endereco.jdbc("detetive_caso"))
                .isEqualTo("jdbc:postgresql://ep-cool-name-123456.us-east-1.aws.neon.tech:5432/detetive_caso?sslmode=require");
        assertThat(endereco.toString()).doesNotContain("npg_Ab12Cd34");
    }

    @Test
    void leOutrosFormatosDeEndereco() {
        Endereco comPortaESimbolos = Endereco.ler("postgres://dono:p%40ss+w%2Frd@servidor:6543/banco");
        assertThat(comPortaESimbolos.senha()).isEqualTo("p@ss+w/rd");
        assertThat(comPortaESimbolos.porta()).isEqualTo(6543);
        assertThat(comPortaESimbolos.jdbc("x")).isEqualTo("jdbc:postgresql://servidor:6543/x");

        Endereco doJava = Endereco.ler("jdbc:postgresql://servidor/banco?user=dono&password=segredo&sslmode=require");
        assertThat(doJava.usuario()).isEqualTo("dono");
        assertThat(doJava.senha()).isEqualTo("segredo");
        assertThat(doJava.banco()).isEqualTo("banco");

        assertThatIllegalStateException().isThrownBy(() -> Endereco.ler("mysql://dono:senha@servidor/banco"))
                .withMessageContaining("postgresql://");
        assertThatIllegalStateException().isThrownBy(() -> Endereco.ler("postgresql://servidor/banco"))
                .withMessageContaining("usuário e a senha");
    }

    // ------------------------------------------------------------ ajudantes

    static String url(String banco) {
        return "jdbc:postgresql://" + postgres.getHost() + ":" + postgres.getMappedPort(5432) + "/" + banco;
    }

    /** Usuários do jogo com as regras e os membros, e os bancos com donos e permissões. */
    private static List<String> retratoDosUsuariosEBancos() {
        List<String> retrato = new ArrayList<>(comoSuperusuario("""
                SELECT r.rolname || ' ' || r.rolcanlogin || ' ' || r.rolconnlimit || ' '
                       || coalesce(array_to_string(r.rolconfig, ' '), '-') || ' '
                       || coalesce((SELECT string_agg(pg_get_userbyid(m.roleid), ',' ORDER BY m.roleid)
                                    FROM pg_auth_members m WHERE m.member = r.oid), '-')
                FROM pg_roles r WHERE r.rolname LIKE 'detetive%' OR r.rolname = 'dono' ORDER BY r.rolname
                """));
        retrato.addAll(comoSuperusuario("""
                SELECT datname || ' ' || pg_get_userbyid(datdba) || ' ' || coalesce(datacl::text, '-')
                FROM pg_database WHERE datname LIKE 'detetive%' ORDER BY datname
                """));
        return retrato;
    }

    static List<String> comoSuperusuario(String sql) {
        try (Connection conexao = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(),
                postgres.getPassword()); Statement comando = conexao.createStatement()) {
            List<String> linhas = new ArrayList<>();
            if (comando.execute(sql)) {
                try (ResultSet resultado = comando.getResultSet()) {
                    while (resultado.next()) {
                        linhas.add(resultado.getString(1));
                    }
                }
            }
            return linhas;
        }
        catch (SQLException erro) {
            throw new IllegalStateException(erro);
        }
    }

    private static int valor(Connection conexao, String sql) throws SQLException {
        try (Statement comando = conexao.createStatement(); ResultSet linha = comando.executeQuery(sql)) {
            linha.next();
            return linha.getInt(1);
        }
    }

    private static String texto(Connection conexao, String sql) throws SQLException {
        try (Statement comando = conexao.createStatement(); ResultSet linha = comando.executeQuery(sql)) {
            linha.next();
            return linha.getString(1);
        }
    }

    /** Espera a consulta da conexão começar a rodar, olhando como superusuário. */
    private static void esperarAteRodar(int pid) throws InterruptedException {
        for (int vez = 0; vez < 50; vez++) {
            if (comoSuperusuario("SELECT state FROM pg_stat_activity WHERE pid = " + pid).contains("active")) {
                return;
            }
            Thread.sleep(50);
        }
        throw new AssertionError("A consulta demorada não começou");
    }
}
