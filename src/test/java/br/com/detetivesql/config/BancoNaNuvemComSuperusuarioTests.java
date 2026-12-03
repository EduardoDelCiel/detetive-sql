package br.com.detetivesql.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Com o endereço de um superusuário (um servidor próprio, por exemplo), a
 * preparação também põe as regras que só ele pode pôr, as mesmas do
 * docker/postgres/01-criar-bancos.sh.
 */
class BancoNaNuvemComSuperusuarioTests {

    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18-alpine");

    static {
        postgres.start();
        BancoNaNuvem.preparar(Map.of(
                "DATABASE_URL", "postgresql://" + postgres.getUsername() + ":" + postgres.getPassword() + "@"
                        + postgres.getHost() + ":" + postgres.getMappedPort(5432) + "/" + postgres.getDatabaseName(),
                "SISTEMA_DB_PASSWORD", "senha-do-sistema",
                "CASO_DB_PASSWORD", "senha-do-caso",
                "JOGADOR_DB_PASSWORD", "senha-do-jogador"));
    }

    @Test
    void cadaUsuarioDoJogadorGanhaTambemAsRegrasDeSuperusuario() {
        assertThat(consultar(postgres.getDatabaseName(), """
                SELECT array_to_string(rolconfig, ' ') FROM pg_roles
                WHERE rolname ~ '^detetive_jogador_[0-9]+$' GROUP BY 1
                """)).containsExactly("default_transaction_read_only=on statement_timeout=5s "
                        + "idle_in_transaction_session_timeout=10s track_activities=off lc_messages=C temp_file_limit=50MB");
    }

    @Test
    void ninguemDerrubaConexoesNoBancoDoCaso() {
        assertThat(consultar("detetive_caso", """
                SELECT has_function_privilege('detetive_jogador_1', 'pg_terminate_backend(integer, bigint)', 'EXECUTE')
                       || ' ' || has_function_privilege('detetive_jogador_1', 'pg_cancel_backend(integer)', 'EXECUTE')
                """)).containsExactly("false false");
    }

    private static List<String> consultar(String banco, String sql) {
        String url = "jdbc:postgresql://" + postgres.getHost() + ":" + postgres.getMappedPort(5432) + "/" + banco;
        try (Connection conexao = DriverManager.getConnection(url, postgres.getUsername(), postgres.getPassword());
                Statement comando = conexao.createStatement(); ResultSet linhas = comando.executeQuery(sql)) {
            List<String> resultado = new ArrayList<>();
            while (linhas.next()) {
                resultado.add(linhas.getString(1));
            }
            return resultado;
        }
        catch (SQLException erro) {
            throw new IllegalStateException(erro);
        }
    }
}
