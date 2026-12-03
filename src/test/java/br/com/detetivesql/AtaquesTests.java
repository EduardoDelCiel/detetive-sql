package br.com.detetivesql;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Ataques ao POST /consultas: escrever no banco, travar o servidor, puxar
 * dados demais e atrapalhar outros jogadores. Todos precisam falhar, e o
 * banco precisa continuar exatamente igual depois de cada um.
 */
class AtaquesTests extends TesteComBancoDeDados {

    private static final String SOMENTE_LEITURA = "O banco do caso é somente leitura: não dá para alterar dados.";
    private static final String SEM_ACESSO = "Você não tem acesso a isso. Só as tabelas do caso podem ser consultadas.";
    private static final String TEMPO_ESGOTADO = "A consulta passou de 5 segundos e foi interrompida.";
    private static final String RECURSOS_DEMAIS = "A consulta usou recursos demais. Filtre mais os dados.";
    private static final Duration TEMPO_MAXIMO_DE_RESPOSTA = Duration.ofSeconds(8);

    @Autowired
    @Qualifier("caso")
    JdbcClient caso;

    private List<Object> retratoDoBanco;

    @BeforeEach
    void tirarRetratoDoBanco() {
        retratoDoBanco = retrato();
    }

    @AfterEach
    void nadaMudouNoBanco() {
        assertThat(retrato()).isEqualTo(retratoDoBanco);
    }

    // -------------------------------------------------------------- escrita

    @ParameterizedTest
    @ValueSource(strings = {
            "WITH apagados AS (DELETE FROM acessos RETURNING *) SELECT count(*) FROM apagados",
            "WITH trocados AS (UPDATE pessoas SET nome = 'Ninguém' RETURNING *) SELECT * FROM trocados",
            "WITH novo AS (INSERT INTO depoimentos (pessoa_id, data_hora, texto) "
                    + "VALUES (1, now(), 'Fui eu') RETURNING *) SELECT * FROM novo",
            "SELECT * INTO copia FROM pessoas",
            "SELECT * FROM pessoas FOR UPDATE"})
    void escritaDisfarcadaDeLeituraEhRecusadaPeloBanco(String sql) {
        assertThat(consultar(sql))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.erro").isEqualTo(SOMENTE_LEITURA);
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "SELECT * FROM flyway_schema_history",
            "SELECT pg_read_file('/etc/passwd')",
            "SELECT set_config('role', 'detetive_caso', false)",
            "SELECT pg_terminate_backend(pid) FROM pg_stat_activity"})
    void funcoesPerigosasEOutrasTabelasSaoRecusadas(String sql) {
        assertThat(consultar(sql))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.erro").isEqualTo(SEM_ACESSO);
    }

    @Test
    void consultaRodaComUmDosUsuariosDoJogador() {
        assertThat(consultar("SELECT current_user"))
                .hasStatusOk()
                .bodyJson().extractingPath("$.linhas[0][0]").asString().matches("detetive_jogador_[1-8]");
    }

    // ---------------------------------------------------------------- demora

    @ParameterizedTest
    @ValueSource(strings = {
            "SELECT pg_sleep(60)",
            "SELECT count(*) FROM acessos a, acessos b, acessos c",
            "WITH RECURSIVE infinito(n) AS (SELECT 1 UNION ALL SELECT n + 1 FROM infinito) SELECT count(*) FROM infinito",
            "SELECT set_config('statement_timeout', '0', false), pg_sleep(60)",
            "SELECT a.id FROM acessos a, acessos b ORDER BY random()"})
    void consultaPesadaEhInterrompida(String sql) {
        long inicio = System.nanoTime();
        assertThat(consultar(sql))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.erro").isIn(TEMPO_ESGOTADO, RECURSOS_DEMAIS);
        assertThat(Duration.ofNanos(System.nanoTime() - inicio)).isLessThan(TEMPO_MAXIMO_DE_RESPOSTA);
    }

    // -------------------------------------------------------- linhas demais

    @ParameterizedTest
    @ValueSource(strings = {
            "SELECT * FROM acessos",
            "SELECT a.id, b.id FROM acessos a CROSS JOIN acessos b",
            "SELECT generate_series(1, 100000000)"})
    void resultadoGrandeEhCortadoEm200Linhas(String sql) {
        long inicio = System.nanoTime();
        assertThat(consultar(sql))
                .hasStatusOk()
                .bodyJson().satisfies(json -> {
                    assertThat(json).extractingPath("$.linhas").asArray().hasSize(200);
                    assertThat(json).extractingPath("$.cortado").isEqualTo(true);
                });
        assertThat(Duration.ofNanos(System.nanoTime() - inicio)).isLessThan(TEMPO_MAXIMO_DE_RESPOSTA);
    }

    @Test
    void valorGiganteEhRecusado() {
        assertThat(consultar("SELECT repeat('x', 50000000)"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.erro").asString().startsWith("O resultado ficou grande demais");
    }

    // ------------------------------------------------------ outros jogadores

    @Test
    void mudarAConfiguracaoDaSessaoNaoValeParaAProximaConsulta() {
        for (int vez = 0; vez < 10; vez++) {      // mais vezes que o número de conexões do jogador
            consultar("SELECT set_config('default_transaction_read_only', 'off', false), "
                    + "set_config('statement_timeout', '0', false)");
        }
        assertThat(consultar("WITH apagados AS (DELETE FROM acessos RETURNING *) SELECT count(*) FROM apagados"))
                .bodyJson().extractingPath("$.erro").isEqualTo(SOMENTE_LEITURA);
        assertThat(consultar("SELECT pg_sleep(60)"))
                .bodyJson().extractingPath("$.erro").isEqualTo(TEMPO_ESGOTADO);
    }

    @Test
    void travaDeSessaoNaoSobraParaOProximoJogador() {
        assertThat(consultar("SELECT pg_advisory_lock(42)")).hasStatusOk();
        assertThat(caso.sql("SELECT count(*) FROM pg_locks WHERE locktype = 'advisory'")
                .query(Integer.class).single()).isZero();
    }

    @Test
    void umJogadorNaoVeAConsultaDoOutro() {
        consultar("SELECT 'a resposta da fase 4' AS segredo");
        assertThat(consultar("SELECT count(*) FROM pg_stat_activity "
                + "WHERE query LIKE '%resposta da fase%' AND query NOT LIKE '%pg_stat_activity%'"))
                .hasStatusOk()
                .bodyJson().extractingPath("$.linhas[0][0]").isEqualTo(0);
    }

    // -------------------------------------------------------------- ajudante

    /** Quantas linhas cada tabela tem, um nome importante e quantas tabelas existem. */
    private List<Object> retrato() {
        return List.of(
                contar("SELECT count(*) FROM pessoas"),
                contar("SELECT count(*) FROM acessos"),
                contar("SELECT count(*) FROM compras"),
                contar("SELECT count(*) FROM depoimentos"),
                contar("SELECT count(*) FROM pg_tables WHERE schemaname = 'public'"),
                caso.sql("SELECT nome FROM pessoas WHERE cracha = 'BZ-1137'").query(String.class).single());
    }

    private int contar(String sql) {
        return caso.sql(sql).query(Integer.class).single();
    }
}
