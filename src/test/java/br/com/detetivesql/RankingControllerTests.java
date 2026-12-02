package br.com.detetivesql;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.IntStream;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * GET /ranking: só quem resolveu o caso, com a melhor tentativa de cada um, por
 * tempo no ranking (o tempo real mais o que as dicas e os erros somam) e, no
 * empate, por consultas. O banco dos testes é compartilhado, então os testes
 * comparam posições, sem contar com uma posição exata.
 */
class RankingControllerTests extends TesteComBancoDeDados {

    @Autowired
    JdbcClient sistema;

    @Test
    void soQuemResolveuOCasoEntraNoRanking() {
        String jogando = cadastrar("Ainda Jogando");
        assertThat(ranking(jogando)).hasStatusOk().bodyJson().satisfies(json -> {
            assertThat(json).extractingPath("$.voce").isNull();
            assertThat(json).extractingPath("$.jogadores[*].nome").asArray().doesNotContain("Ainda Jogando");
        });
        long terminaram = sistema.sql("""
                        SELECT count(DISTINCT jogador_id) FROM tentativas
                        WHERE terminou_em IS NOT NULL AND NOT treino AND caso = 1
                        """)
                .query(Long.class).single();
        assertThat(ranking(null)).bodyJson().extractingPath("$.total").isEqualTo((int) terminaram);
    }

    @Test
    void mostraNomeTempoEConsultasDeQuemTerminou() {
        String token = terminado("Rápida do Ranking", 754, 12, 0, 0, 0);
        assertThat(ranking(token)).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                {"voce": {"nome": "Rápida do Ranking", "segundos": 754, "segundosReais": 754,
                          "consultas": 12, "dicas": 0, "erros": 0}}
                """);
    }

    @Test
    void dicasEErrosSomamTempoNoRanking() {
        // 600 s + 2 dicas leves (2 × 60 s) + 1 resposta revelada (300 s) + 2 erros (2 × 60 s) = 1140 s
        String token = terminado("Com Ajuda", 600, 5, 2, 1, 2);
        assertThat(ranking(token)).bodyJson().isLenientlyEqualTo("""
                {"voce": {"segundos": 1140, "segundosReais": 600, "consultas": 5, "dicas": 3, "erros": 2}}
                """);
    }

    @Test
    void quemTemMenosTempoFicaNaFrenteENoEmpateQuemExecutouMenosConsultas() {
        String devagar = terminado("Devagar e Sempre", 500, 10, 0, 0, 0);
        String empateComMenosConsultas = terminado("Empate Econômico", 500, 4, 0, 0, 0);
        String rapido = terminado("Rápido e Gastador", 400, 50, 0, 0, 0);
        String rapidoComResposta = terminado("Rápido com Resposta", 300, 1, 0, 1, 0); // 300 s + 300 s da resposta
        assertThat(List.of(posicao(rapido), posicao(empateComMenosConsultas), posicao(devagar), posicao(rapidoComResposta)))
                .isSorted()
                .doesNotHaveDuplicates();
    }

    @Test
    void aListaVemEmOrdemComNoMaximoDezColocacoes() {
        IntStream.range(0, 11).forEach(i -> terminado("Lista " + i, 1 + i, 1, 0, 0, 0));
        String corpo = corpo(ranking(null));
        List<Integer> posicoes = JsonPath.read(corpo, "$.jogadores[*].posicao");
        List<Integer> segundos = JsonPath.read(corpo, "$.jogadores[*].segundos");
        assertThat(posicoes).containsExactly(1, 2, 3, 4, 5, 6, 7, 8, 9, 10);
        assertThat(segundos).isSorted();
    }

    @Test
    void quemFicouForaDaListaTambemVeASuaPosicao() {
        IntStream.range(0, 10).forEach(i -> terminado("Veloz " + i, 1, 1, 0, 0, 0));
        String lento = terminado("Muito Lento", 999_999, 1, 0, 0, 0);
        String corpo = corpo(ranking(lento));
        int total = JsonPath.read(corpo, "$.total");
        assertThat((int) JsonPath.read(corpo, "$.voce.posicao")).isGreaterThan(10).isLessThanOrEqualTo(total);
        assertThat((List<String>) JsonPath.read(corpo, "$.jogadores[*].nome")).doesNotContain("Muito Lento");
    }

    @Test
    void oRankingFicaComAMelhorTentativaDeCadaJogador() {
        long totalAntes = total();
        String token = terminado("Persistente", 900, 20, 0, 0, 0);
        assertThat(ranking(token)).bodyJson()
                .isLenientlyEqualTo("{\"voce\": {\"segundos\": 900, \"consultas\": 20, \"tentativa\": 1}}");

        // enquanto a segunda tentativa está em andamento, vale a primeira
        tentarDeNovo(token);
        assertThat(ranking(token)).bodyJson().isLenientlyEqualTo("{\"voce\": {\"segundos\": 900, \"tentativa\": 1}}");

        // uma tentativa melhor muda a colocação
        terminarTentativa(token, 2, 300, 6, 0, 0, 0);
        assertThat(ranking(token)).bodyJson()
                .isLenientlyEqualTo("{\"voce\": {\"segundos\": 300, \"consultas\": 6, \"tentativa\": 2}}");

        // uma tentativa pior não muda nada
        tentarDeNovo(token);
        terminarTentativa(token, 3, 1200, 2, 0, 0, 0);
        assertThat(ranking(token)).bodyJson().isLenientlyEqualTo("{\"voce\": {\"segundos\": 300, \"tentativa\": 2}}");

        // e o jogador conta uma vez só, com três tentativas
        assertThat(total()).isEqualTo(totalAntes + 1);
    }

    @Test
    void asEstrelasMostramODesempenhoDaTentativa() {
        // dicas leves não tiram estrela; a dica que mostra a resposta tira uma, e errar tira outra
        assertThat(estrelas(terminado("Três Estrelas", 100, 1, 2, 0, 0))).isEqualTo(3);
        assertThat(estrelas(terminado("Duas Estrelas", 100, 1, 0, 1, 0))).isEqualTo(2);
        assertThat(estrelas(terminado("Também Duas", 100, 1, 0, 0, 1))).isEqualTo(2);
        assertThat(estrelas(terminado("Uma Estrela", 100, 1, 0, 2, 3))).isEqualTo(1);
    }

    @Test
    void oRankingNaoTemFimEContinuaEmPaginas() {
        IntStream.range(0, 12).forEach(i -> terminado("Página " + i, 1 + i, 1, 0, 0, 0));
        String segundaPagina = corpo(mvc.get().uri("/ranking?depois-de=10").exchange());
        List<Integer> posicoes = JsonPath.read(segundaPagina, "$.jogadores[*].posicao");
        assertThat(posicoes).isNotEmpty().hasSizeLessThanOrEqualTo(10);
        assertThat(posicoes).isEqualTo(IntStream.range(11, 11 + posicoes.size()).boxed().toList());
        assertThat(mvc.get().uri("/ranking?depois-de=-1")).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void quemEstaNoRankingVeQuemEstaLogoAntesELogoDepois() {
        IntStream.range(0, 3).forEach(i -> terminado("Antes do Meio " + i, 40_000 + i, 1, 0, 0, 0));
        String meio = terminado("Bem no Meio", 40_010, 1, 0, 0, 0);
        IntStream.range(0, 3).forEach(i -> terminado("Depois do Meio " + i, 40_020 + i, 1, 0, 0, 0));
        String corpo = corpo(ranking(meio));
        int posicao = JsonPath.read(corpo, "$.voce.posicao");
        List<Integer> vizinhos = JsonPath.read(corpo, "$.vizinhos[*].posicao");
        assertThat(vizinhos).containsExactly(posicao - 2, posicao - 1, posicao, posicao + 1, posicao + 2);
        assertThat((List<String>) JsonPath.read(corpo, "$.vizinhos[*].nome")).contains("Bem no Meio");
        assertThat(ranking(null)).bodyJson().extractingPath("$.vizinhos").asArray().isEmpty();
    }

    @Test
    void naoPrecisaDeTokenETokenInvalidoNaoAtrapalha() {
        assertThat(ranking(null)).hasStatusOk().bodyJson().extractingPath("$.voce").isNull();
        assertThat(mvc.get().uri("/ranking").header("Authorization", "Bearer token-que-nao-existe"))
                .hasStatusOk().bodyJson().extractingPath("$.voce").isNull();
    }

    @Test
    void aRespostaTrazAsRegrasDoTempo() {
        assertThat(ranking(null)).bodyJson().isLenientlyEqualTo("""
                {"regras": {"segundosPorDica": 60, "segundosPelaResposta": 300, "segundosPorErro": 60}}
                """);
    }

    /** Cadastra um jogador e termina a primeira tentativa dele direto no banco (veja terminarTentativa). */
    private String terminado(String nome, int segundos, int consultas, int dicasLeves, int respostasReveladas,
            int erros) {
        String token = cadastrar(nome);
        terminarTentativa(token, 1, segundos, consultas, dicasLeves, respostasReveladas, erros);
        return token;
    }

    /** Termina a tentativa direto no banco, com o tempo, as consultas, as dicas e os erros pedidos. */
    private void terminarTentativa(String token, int tentativa, int segundos, int consultas, int dicasLeves,
            int respostasReveladas, int erros) {
        long id = sistema.sql("SELECT id FROM jogadores WHERE token_hash = ?").params(Sha256.hex(token))
                .query(Long.class).single();
        sistema.sql("UPDATE progresso SET concluida_em = now() WHERE jogador_id = ? AND tentativa = ?")
                .params(id, tentativa).update();
        sistema.sql("UPDATE tentativas SET terminou_em = comecou_em + ? * interval '1 second' WHERE jogador_id = ? AND numero = ?")
                .params(segundos, id, tentativa).update();
        for (int i = 0; i < consultas; i++) {
            sistema.sql("INSERT INTO consultas (jogador_id, tentativa, fase, comando, deu_certo) VALUES (?, ?, 1, 'SELECT 1', true)")
                    .params(id, tentativa).update();
        }
        for (int i = 0; i < dicasLeves; i++) {
            sistema.sql("INSERT INTO dicas_abertas (jogador_id, tentativa, fase, numero) VALUES (?, ?, ?, ?)")
                    .params(id, tentativa, 1 + i / 3, 1 + i % 3).update();
        }
        for (int i = 0; i < respostasReveladas; i++) {
            sistema.sql("INSERT INTO dicas_abertas (jogador_id, tentativa, fase, numero) VALUES (?, ?, ?, 4)")
                    .params(id, tentativa, 1 + i).update();
        }
        for (int i = 0; i < erros; i++) {
            sistema.sql("INSERT INTO respostas (jogador_id, tentativa, fase, resposta, acertou) VALUES (?, ?, 1, 'chute', false)")
                    .params(id, tentativa).update();
        }
    }

    private void tentarDeNovo(String token) {
        assertThat(mvc.post().uri("/tentativas").header("Authorization", "Bearer " + token))
                .hasStatus(HttpStatus.CREATED);
    }

    private int posicao(String token) {
        return JsonPath.read(corpo(ranking(token)), "$.voce.posicao");
    }

    private int estrelas(String token) {
        return JsonPath.read(corpo(ranking(token)), "$.voce.estrelas");
    }

    private long total() {
        return ((Number) JsonPath.read(corpo(ranking(null)), "$.total")).longValue();
    }

    private MvcTestResult ranking(String token) {
        return token == null
                ? mvc.get().uri("/ranking").exchange()
                : mvc.get().uri("/ranking").header("Authorization", "Bearer " + token).exchange();
    }

    private static String corpo(MvcTestResult resultado) {
        return new String(resultado.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
    }
}
