package br.com.detetivesql.consulta;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNoException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** O validador sozinho, sem banco: o que conta como um comando e o que conta como leitura. */
class ValidadorDeSqlTests {

    private final ValidadorDeSql validador = new ValidadorDeSql();

    @ParameterizedTest
    @ValueSource(strings = {
            "SELECT 1",
            "select 1;",
            "  SELECT 1 ;  -- fim",
            "(SELECT 1) UNION (SELECT 2)",
            "WITH x AS (SELECT 1) SELECT * FROM x",
            "TABLE pessoas",
            "VALUES (1), (2)",
            "-- comentário com ; no meio\nSELECT 1",
            "/* comentário /* dentro de outro */ com ; */ SELECT 1",
            "SELECT ';'",
            "SELECT 'it''s; ok'",
            "SELECT E'it\\'s; ok'",
            "SELECT \"nome;estranho\" FROM pessoas",
            "SELECT $$;$$",
            "SELECT $tag$ ; $tag$"})
    void aceitaUmComandoDeLeitura(String sql) {
        assertThatNoException().isThrownBy(() -> validador.validar(sql));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "SELECT 1; SELECT 2",
            "SELECT 1;DELETE FROM acessos",
            "SELECT ';'; DROP TABLE pessoas",
            "SELECT $$;$$; SELECT 2",
            "SELECT 1 /* ; */; SELECT 2"})
    void recusaDoisComandos(String sql) {
        assertThatExceptionOfType(ConsultaRecusadaException.class)
                .isThrownBy(() -> validador.validar(sql))
                .withMessage("Envie um comando por vez.");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "DELETE FROM acessos",
            "update pessoas set nome = 'x'",
            "DROP TABLE pessoas",
            "INSERT INTO pessoas VALUES (1)",
            "CREATE TABLE x (id int)",
            "SET statement_timeout = 0",
            "EXPLAIN ANALYZE SELECT 1",
            "COPY pessoas TO STDOUT",
            "DO $$ BEGIN END $$",
            "  -- só um comentário antes\n  DELETE FROM acessos"})
    void recusaOQueNaoEhLeitura(String sql) {
        assertThatExceptionOfType(ConsultaRecusadaException.class)
                .isThrownBy(() -> validador.validar(sql))
                .withMessage("Só consultas de leitura são aceitas: comece com SELECT ou WITH.");
    }

    @Test
    void devolveSoOComando() {
        assertThat(validador.validar("  SELECT 1 ;  -- fim")).isEqualTo("SELECT 1");
    }

    @Test
    void recusaConsultaVaziaOuGrandeDemais() {
        assertThatExceptionOfType(ConsultaRecusadaException.class)
                .isThrownBy(() -> validador.validar("  \n "))
                .withMessage("Escreva uma consulta SQL.");
        assertThatExceptionOfType(ConsultaRecusadaException.class)
                .isThrownBy(() -> validador.validar("SELECT " + "1".repeat(ValidadorDeSql.TAMANHO_MAXIMO)))
                .withMessage("A consulta passou de 10.000 caracteres.");
    }
}
