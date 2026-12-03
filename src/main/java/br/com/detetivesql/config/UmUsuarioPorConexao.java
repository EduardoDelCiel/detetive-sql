package br.com.detetivesql.config;

import java.io.PrintWriter;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.SQLFeatureNotSupportedException;
import java.sql.SQLTransientConnectionException;
import java.util.Properties;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import java.util.logging.Logger;

import javax.sql.DataSource;

import org.postgresql.Driver;

/**
 * As conexões que rodam o SQL do jogador, cada uma com o seu próprio usuário
 * do banco: detetive_jogador_1, detetive_jogador_2 e assim por diante. Duas
 * conexões abertas nunca usam o mesmo usuário.
 *
 * <p>Por quê: no PostgreSQL, quem entra com um usuário enxerga a consulta que
 * está rodando nas outras conexões desse mesmo usuário (pg_stat_activity) e
 * pode derrubá-las (pg_terminate_backend). Com um usuário por conexão, a
 * consulta de um jogador não enxerga nem derruba a de outro. No banco do
 * Docker, o 01-criar-bancos.sh já impede isso com o superusuário; num banco
 * gerenciado, como o Neon, não existe superusuário, e é esta classe que
 * protege. As permissões, a leitura das tabelas dos casos, ficam no grupo
 * detetive_jogador, de que todos esses usuários são membros.
 *
 * <p>O pool continua sendo o Hikari, com as mesmas regras: quando precisa de
 * uma conexão nova, ele pede a esta classe, que entra com um usuário livre;
 * quando o Hikari fecha a conexão, o usuário volta para o fim da fila. Por
 * isso precisa haver mais usuários do que conexões no pool: os que sobram
 * cobrem a troca de uma conexão velha por uma nova.
 */
final class UmUsuarioPorConexao implements DataSource {

    private final Driver driver = new Driver();
    private final String url;
    private final String senha;
    private final Supplier<Properties> propriedadesDoDriver;
    private final BlockingQueue<String> livres = new LinkedBlockingQueue<>();
    private final int usuarios;
    private volatile int segundosParaEntrar;

    /**
     * prefixo é o nome do grupo (detetive_jogador), e os usuários são o
     * prefixo seguido de _1 até _usuarios, todos com a mesma senha.
     * propriedadesDoDriver são as do application.yml, como o maxResultBuffer:
     * o Hikari não as passa adiante quando recebe uma DataSource pronta.
     */
    UmUsuarioPorConexao(String url, String prefixo, String senha, int usuarios, Supplier<Properties> propriedadesDoDriver) {
        if (usuarios < 2) {
            throw new IllegalArgumentException("Com um usuário por conexão, são precisos ao menos 2 usuários.");
        }
        this.url = url;
        this.senha = senha;
        this.usuarios = usuarios;
        this.propriedadesDoDriver = propriedadesDoDriver;
        for (int numero = 1; numero <= usuarios; numero++) {
            livres.add(prefixo + "_" + numero);
        }
    }

    @Override
    public Connection getConnection() throws SQLException {
        String usuario = livres.poll();
        if (usuario == null) {
            // O Hikari tenta de novo daqui a pouco, quando alguma conexão já tiver fechado
            throw new SQLTransientConnectionException("Os " + usuarios + " usuários do jogador já estão em uso: "
                    + "configure mais usuários do que conexões no pool.");
        }
        try {
            Properties propriedades = new Properties();
            propriedades.putAll(propriedadesDoDriver.get());
            propriedades.setProperty("user", usuario);
            propriedades.setProperty("password", senha);
            if (segundosParaEntrar > 0) {
                propriedades.setProperty("loginTimeout", Integer.toString(segundosParaEntrar));
            }
            Connection conexao = driver.connect(url, propriedades);
            if (conexao == null) {
                throw new SQLException("O endereço do banco do jogador não é do PostgreSQL: " + url);
            }
            return devolverOUsuarioAoFechar(conexao, usuario);
        }
        catch (SQLException | RuntimeException erro) {
            livres.add(usuario);
            throw erro;
        }
    }

    /**
     * A mesma conexão, que devolve o usuário para a fila quando o Hikari a
     * fecha, de propósito ou porque ela caiu.
     */
    private Connection devolverOUsuarioAoFechar(Connection conexao, String usuario) {
        AtomicBoolean devolvido = new AtomicBoolean();
        return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(), new Class<?>[] {Connection.class},
                (proxy, metodo, argumentos) -> switch (metodo.getName()) {
                    case "close", "abort" -> {
                        try {
                            yield repassar(conexao, metodo, argumentos);
                        }
                        finally {
                            if (devolvido.compareAndSet(false, true)) {
                                livres.add(usuario);
                            }
                        }
                    }
                    case "equals" -> proxy == argumentos[0];
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "toString" -> "conexão do jogador com o usuário " + usuario + " (" + conexao + ")";
                    default -> repassar(conexao, metodo, argumentos);
                });
    }

    private static Object repassar(Connection conexao, Method metodo, Object[] argumentos) throws Throwable {
        try {
            return metodo.invoke(conexao, argumentos);
        }
        catch (InvocationTargetException erro) {
            throw erro.getCause();
        }
    }

    /** Quantos usuários estão livres agora, para os testes. */
    int livres() {
        return livres.size();
    }

    @Override
    public Connection getConnection(String usuario, String senha) throws SQLException {
        throw new SQLFeatureNotSupportedException("Aqui cada conexão escolhe o próprio usuário.");
    }

    @Override
    public void setLoginTimeout(int segundos) {
        this.segundosParaEntrar = segundos;
    }

    @Override
    public int getLoginTimeout() {
        return segundosParaEntrar;
    }

    @Override
    public PrintWriter getLogWriter() {
        return null;
    }

    @Override
    public void setLogWriter(PrintWriter saida) {
        // sem log próprio: os erros chegam ao Hikari, que registra
    }

    @Override
    public Logger getParentLogger() throws SQLFeatureNotSupportedException {
        throw new SQLFeatureNotSupportedException();
    }

    @Override
    public <T> T unwrap(Class<T> tipo) throws SQLException {
        if (tipo.isInstance(this)) {
            return tipo.cast(this);
        }
        throw new SQLException("Não é um " + tipo.getName());
    }

    @Override
    public boolean isWrapperFor(Class<?> tipo) {
        return tipo.isInstance(this);
    }
}
