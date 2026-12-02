package br.com.detetivesql;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.IntStream;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * GET /ranking: só quem resolveu o caso, por tempo no ranking (o tempo real
 * mais o que as dicas e os erros somam) e, no empate, por consultas. O banco
 * dos testes é compartilhado, então os testes comparam posições, sem contar
 * com uma posição exata.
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
        long terminaram = sistema.sql("SELECT count(*) FROM jogadores WHERE terminou_em IS NOT NULL")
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

    /** Cadastra um jogador e termina o caso dele direto no banco, com o tempo, as consultas, as dicas e os erros pedidos. */
    private String terminado(String nome, int segundos, int consultas, int dicasLeves, int respostasReveladas,
            int erros) {
        String token = cadastrar(nome);
        long id = sistema.sql("SELECT id FROM jogadores WHERE token_hash = ?").params(Sha256.hex(token))
                .query(Long.class).single();
        sistema.sql("UPDATE progresso SET concluida_em = now() WHERE jogador_id = ?").params(id).update();
        sistema.sql("UPDATE jogadores SET terminou_em = comecou_em + ? * interval '1 second' WHERE id = ?")
                .params(segundos, id).update();
        for (int i = 0; i < consultas; i++) {
            sistema.sql("INSERT INTO consultas (jogador_id, fase, comando, deu_certo) VALUES (?, 1, 'SELECT 1', true)")
                    .params(id).update();
        }
        for (int i = 0; i < dicasLeves; i++) {
            sistema.sql("INSERT INTO dicas_abertas (jogador_id, fase, numero) VALUES (?, ?, ?)")
                    .params(id, 1 + i / 3, 1 + i % 3).update();
        }
        for (int i = 0; i < respostasReveladas; i++) {
            sistema.sql("INSERT INTO dicas_abertas (jogador_id, fase, numero) VALUES (?, ?, 4)").params(id, 1 + i).update();
        }
        for (int i = 0; i < erros; i++) {
            sistema.sql("INSERT INTO respostas (jogador_id, fase, resposta, acertou) VALUES (?, 1, 'chute', false)")
                    .params(id).update();
        }
        return token;
    }

    private int posicao(String token) {
        return JsonPath.read(corpo(ranking(token)), "$.voce.posicao");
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
