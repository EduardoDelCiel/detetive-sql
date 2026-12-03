package br.com.detetivesql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * O usuário detetive_jogador, direto no banco, sem passar pela aplicação:
 * ele lê as tabelas do caso e não consegue fazer mais nada.
 */
class UsuarioDoJogadorTests extends TesteComBancoDeDados {

    @Autowired
    @Qualifier("caso")
    JdbcClient caso;

    @Test
    void selectFunciona() throws SQLException {
        try (Connection conexao = conectarComoJogador();
                Statement comando = conexao.createStatement();
                ResultSet resultado = comando.executeQuery("SELECT nome FROM pessoas WHERE cracha = 'BZ-0256'")) {
            assertThat(resultado.next()).isTrue();
            assertThat(resultado.getString("nome")).isEqualTo("Otávio Prates");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "UPDATE pessoas SET nome = 'Ninguém'",
            "DELETE FROM acessos",
            "INSERT INTO pessoas (id, nome, cracha, funcao) VALUES (999, 'Intruso', 'BZ-0999', 'mentor')",
            "DROP TABLE depoimentos",
            "TRUNCATE compras",
            "CREATE TABLE copia (id integer)",
            "ALTER TABLE pessoas ADD COLUMN culpado boolean",
            "GRANT SELECT ON pessoas TO PUBLIC",
            "SELECT * FROM flyway_schema_history",
            "SELECT pg_terminate_backend(pg_backend_pid())"})
    void escritaEOutrasAcoesSaoRecusadas(String sql) throws SQLException {
        try (Connection conexao = conectarComoJogador(); Statement comando = conexao.createStatement()) {
            assertThatExceptionOfType(SQLException.class).isThrownBy(() -> comando.execute(sql));
        }
        assertThat(caso.sql("SELECT count(*) FROM pessoas").query(Integer.class).single()).isEqualTo(74);
        assertThat(caso.sql("SELECT count(*) FROM acessos").query(Integer.class).single()).isGreaterThan(2_000);
    }

    /** Os usuários de uma conexão só (detetive_jogador_1 a _8) herdam a leitura e as mesmas regras. */
    @ParameterizedTest
    @ValueSource(strings = {"detetive_jogador_1", "detetive_jogador_8"})
    void osUsuariosDeUmaConexaoSoTemAsMesmasRegras(String usuario) throws SQLException {
        try (Connection conexao = DriverManager.getConnection(url("detetive_caso"), usuario, SENHA_JOGADOR);
                Statement comando = conexao.createStatement()) {
            try (ResultSet resultado = comando.executeQuery("SELECT count(*) FROM pessoas")) {
                assertThat(resultado.next()).isTrue();
                assertThat(resultado.getInt(1)).isEqualTo(74);
            }
            for (String proibido : List.of("DELETE FROM acessos", "SELECT * FROM flyway_schema_history",
                    "SELECT pg_terminate_backend(pg_backend_pid())")) {
                assertThatExceptionOfType(SQLException.class).isThrownBy(() -> comando.execute(proibido));
            }
        }
        assertThatExceptionOfType(SQLException.class)
                .isThrownBy(() -> DriverManager.getConnection(url("detetive_sistema"), usuario, SENHA_JOGADOR))
                .withMessageContaining("permission denied");
        assertThat(caso.sql("SELECT count(*) FROM acessos").query(Integer.class).single()).isGreaterThan(2_000);
    }

    @Test
    void naoEntraNoBancoDoSistema() {
        assertThatExceptionOfType(SQLException.class)
                .isThrownBy(() -> DriverManager.getConnection(url("detetive_sistema"), "detetive_jogador", SENHA_JOGADOR))
                .withMessageContaining("permission denied");
    }

    private Connection conectarComoJogador() throws SQLException {
        return DriverManager.getConnection(url("detetive_caso"), "detetive_jogador", SENHA_JOGADOR);
    }
}
