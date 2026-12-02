package br.com.detetivesql;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.List;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * Uma partida inteira pela API, do cadastro até o culpado, como um jogador
 * faria: cada resposta sai do resultado das consultas dele.
 */
class PartidaCompletaTests extends TesteComBancoDeDados {

    @Autowired
    JdbcClient sistema;

    @Test
    void doCadastroAteOCulpado() {
        // Cadastro: o tempo começa
        MvcTestResult cadastro = mvc.post().uri("/jogadores").contentType(MediaType.APPLICATION_JSON)
                .content(json("nome", "Sherlock da Silva")).exchange();
        assertThat(cadastro).hasStatus(HttpStatus.CREATED);
        String token = JsonPath.read(corpo(cadastro), "$.token");

        // No mapa, a pessoa abre o caso 1: o relógio do caso começa aqui
        assertThat(abrirCaso(token, 1)).hasStatusOk();

        // Fase 1 (WHERE): quais crachás entraram na sala entre 22h e 23h?
        assertThat(faseAtual(token)).bodyJson().extractingPath("$.titulo").isEqualTo("A porta que lembra de tudo");
        List<String> crachas = primeiraColuna(consultar(token, """
                SELECT DISTINCT cracha FROM acessos
                WHERE local = 'Sala do Troféu' AND resultado = 'liberado'
                  AND data_hora BETWEEN '2026-11-13 22:00' AND '2026-11-13 23:00'
                """));
        assertThat(responder(token, "BZ-0190")).bodyJson().extractingPath("$.acertou").isEqualTo(false);
        assertThat(responder(token, String.join(", ", crachas)))
                .bodyJson().isLenientlyEqualTo("{\"acertou\": true, \"terminou\": false}");

        // Fase 2 (JOIN): de quem é o crachá que entrou depois que a Zuleide viu o pato?
        assertThat(faseAtual(token)).bodyJson().extractingPath("$.titulo").isEqualTo("Cada um com sua versão");
        List<String> dono = primeiraColuna(consultar(token, """
                SELECT p.nome FROM acessos a JOIN pessoas p ON p.cracha = a.cracha
                WHERE a.local = 'Sala do Troféu' AND a.resultado = 'liberado'
                  AND a.data_hora > '2026-11-13 22:35:48' AND a.data_hora <= '2026-11-13 23:00'
                """));
        assertThat(responder(token, dono.getFirst())).bodyJson().extractingPath("$.acertou").isEqualTo(true);

        // Fase 3 (datas e subconsultas): quem comprou a mochila e estava no almoço de quarta?
        assertThat(faseAtual(token)).bodyJson().extractingPath("$.titulo").isEqualTo("A mochila verde-limão");
        List<String> suspeitos = primeiraColuna(consultar(token, """
                SELECT DISTINCT p.nome FROM compras c JOIN pessoas p ON p.id = c.pessoa_id
                WHERE c.produto = 'Mochila Bug Zero verde-limão'
                  AND c.data_hora >= '2026-11-13' AND c.data_hora < '2026-11-13 22:50'
                  AND p.cracha IN (SELECT cracha FROM acessos WHERE local = 'Refeitório'
                                   AND data_hora BETWEEN '2026-11-11 12:00' AND '2026-11-11 13:00')
                """));
        assertThat(responder(token, String.join("; ", suspeitos))).bodyJson().extractingPath("$.acertou").isEqualTo(true);

        // Fase 4 (GROUP BY): entre eles, quem mais esteve na sala na semana do evento?
        assertThat(faseAtual(token)).bodyJson().extractingPath("$.titulo").isEqualTo("Quem rondava o pato");
        List<String> ranking = primeiraColuna(consultar(token, """
                SELECT p.nome FROM acessos a JOIN pessoas p ON p.cracha = a.cracha
                WHERE a.local = 'Sala do Troféu' AND a.resultado = 'liberado'
                  AND a.data_hora >= '2026-11-09' AND a.data_hora < '2026-11-16'
                  AND p.nome IN ('%s')
                GROUP BY p.nome ORDER BY count(*) DESC
                """.formatted(String.join("', '", suspeitos))));
        assertThat(ranking.getFirst()).isEqualTo("Murilo Tavares");
        assertThat(responder(token, ranking.getFirst()))
                .bodyJson().isLenientlyEqualTo("{\"acertou\": true, \"terminou\": true}");

        // Caso resolvido
        assertThat(faseAtual(token)).bodyJson().extractingPath("$.terminou").isEqualTo(true);
        assertThat(registro(token, """
                SELECT j.nome || ' terminou: ' || (SELECT t.terminou_em > t.comecou_em FROM tentativas t
                                                   WHERE t.jogador_id = j.id AND t.numero = 1)
                       || ' | consultas: ' || (SELECT count(*) FROM consultas c WHERE c.jogador_id = j.id AND c.deu_certo)
                       || ' | respostas: ' || (SELECT count(*) FROM respostas r WHERE r.jogador_id = j.id)
                       || ' | fases concluídas: ' || (SELECT count(*) FROM progresso p
                                                      WHERE p.jogador_id = j.id AND p.concluida_em IS NOT NULL)
                FROM jogadores j WHERE j.token_hash = ?
                """))
                .isEqualTo("Sherlock da Silva terminou: true | consultas: 4 | respostas: 5 | fases concluídas: 4");
        assertThat(registro(token, """
                SELECT string_agg(c.fase::text, ',' ORDER BY c.id) FROM consultas c
                JOIN jogadores j ON j.id = c.jogador_id WHERE j.token_hash = ?
                """))
                .isEqualTo("1,2,3,4");
    }

    private List<String> primeiraColuna(MvcTestResult consulta) {
        assertThat(consulta).hasStatusOk();
        return JsonPath.read(corpo(consulta), "$.linhas[*][0]");
    }

    private String registro(String token, String sql) {
        return sistema.sql(sql).params(Sha256.hex(token)).query(String.class).single();
    }

    private static String corpo(MvcTestResult resultado) {
        return new String(resultado.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
    }
}
