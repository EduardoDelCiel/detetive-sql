package br.com.detetivesql;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * O mapa da campanha: abrir um caso, continuar a investigação, treinar uma fase
 * já resolvida (sem valer no ranking) e o ranking geral.
 */
class CasoControllerTests extends TesteComBancoDeDados {

    private static final String[] RESPOSTAS = {
            "BZ-0001, BZ-0256, BZ-0315, BZ-0777",
            "Otávio Prates",
            "Diego Fontes, Murilo Tavares, Renata Kobayashi",
            "Murilo Tavares" };

    @Autowired
    JdbcClient sistema;

    @Test
    void quemAcabouDeSeCadastrarVeOCaso1LiberadoNoMapa() {
        String token = cadastrarSemAbrir("Recém-Chegada");
        assertThat(mapa(token)).hasStatusOk().bodyJson().satisfies(json -> {
            assertThat(json).isLenientlyEqualTo("""
                    {"agente": "Recém-Chegada", "casoAtual": null,
                     "casos": [{"numero": 1, "titulo": "O sumiço do troféu", "lugar": "Bug Zero", "liberado": true,
                                "resolvido": false, "emAndamento": false, "estrelas": null, "segundos": null},
                               {"numero": 2, "titulo": "Cadê o Pipoca?", "lugar": "Parque Girassol", "liberado": false,
                                "resolvido": false, "emAndamento": false, "estrelas": null, "segundos": null,
                                "historia": null},
                               {"numero": 3, "titulo": "O Fantasma do Museu", "lugar": "Museu Monteverde", "liberado": false,
                                "resolvido": false, "emAndamento": false, "estrelas": null, "segundos": null,
                                "historia": null},
                               {"numero": 4, "titulo": "Morte no Expresso Aurora", "lugar": "Expresso Aurora",
                                "liberado": false, "resolvido": false, "emAndamento": false, "estrelas": null,
                                "segundos": null, "historia": null},
                               {"numero": 5, "titulo": "Nevasca no Hotel Pico Gelado", "lugar": "Hotel Pico Gelado",
                                "liberado": false, "resolvido": false, "emAndamento": false, "estrelas": null,
                                "segundos": null, "historia": null}]}
                    """);
            assertThat(json).extractingPath("$.casos[0].historia").asString().startsWith("Sexta-feira, 13 de novembro");
            assertThat(json).extractingPath("$.casos[0].fases[*].conceito").asArray()
                    .containsExactly("WHERE", "JOIN", "Datas e subconsultas", "GROUP BY");
            assertThat(json).extractingPath("$.casos[0].fases[*].liberada").asArray().containsOnly(false);
            assertThat(json).extractingPath("$.casos[1].fases[*].conceito").asArray()
                    .containsExactly("ILIKE, ORDER BY e LIMIT", "JOIN com horários", "UNION", "COUNT(DISTINCT) e HAVING");
            assertThat(json).extractingPath("$.casos[2].fases[*].conceito").asArray()
                    .containsExactly("EXCEPT", "IS NULL", "LEFT JOIN", "INTERSECT");
            assertThat(json).extractingPath("$.casos[3].fases[*].conceito").asArray()
                    .containsExactly("Mesma tabela, dois JOINs", "NOT EXISTS", "EXISTS", "Self join");
            assertThat(json).extractingPath("$.casos[4].fases[*].conceito").asArray()
                    .containsExactly("WITH", "ROW_NUMBER", "LAG", "Várias etapas com WITH");
        });
    }

    @Test
    void aListaDosCasosEhPublica() {
        assertThat(mvc.get().uri("/casos")).hasStatusOk().bodyJson()
                .isLenientlyEqualTo("""
                        [{"numero": 1, "titulo": "O sumiço do troféu", "lugar": "Bug Zero"},
                         {"numero": 2, "titulo": "Cadê o Pipoca?", "lugar": "Parque Girassol"},
                         {"numero": 3, "titulo": "O Fantasma do Museu", "lugar": "Museu Monteverde"},
                         {"numero": 4, "titulo": "Morte no Expresso Aurora", "lugar": "Expresso Aurora"},
                         {"numero": 5, "titulo": "Nevasca no Hotel Pico Gelado", "lugar": "Hotel Pico Gelado"}]
                        """);
    }

    @Test
    void semCasoAbertoAsAcoesPedemParaEscolherNoMapa() {
        String token = cadastrarSemAbrir("Sem Caso");
        assertThat(faseAtual(token)).hasStatus(HttpStatus.CONFLICT)
                .bodyJson().extractingPath("$.erro").isEqualTo("Escolha um caso no mapa para começar a investigar.");
        assertThat(consultar(token, "SELECT 1")).hasStatus(HttpStatus.CONFLICT);
        assertThat(responder(token, "BZ-0001")).hasStatus(HttpStatus.CONFLICT);
    }

    @Test
    void abrirOCasoComecaNaFase1ComATrilhaDoCaso() {
        String token = cadastrarSemAbrir("Abre Caso");
        assertThat(abrirCaso(token, 1)).hasStatusOk().bodyJson().isLenientlyEqualTo("{\"caso\": 1, \"treino\": false}");
        assertThat(faseAtual(token)).hasStatusOk().bodyJson().satisfies(json -> {
            assertThat(json).isLenientlyEqualTo("""
                    {"terminou": false, "numero": 1, "caso": {"numero": 1, "titulo": "O sumiço do troféu", "lugar": "Bug Zero"},
                     "investigacao": {"tentativa": 1, "treino": false}}
                    """);
            assertThat(json).extractingPath("$.trilha[*].ordem").asArray().containsExactly(1, 2, 3, 4);
        });
        assertThat(mapa(token)).bodyJson().satisfies(json -> {
            assertThat(json).isLenientlyEqualTo("""
                    {"casoAtual": 1, "casos": [{"numero": 1, "emAndamento": true}, {"numero": 2, "emAndamento": false},
                                               {"numero": 3, "emAndamento": false}, {"numero": 4, "emAndamento": false},
                                               {"numero": 5, "emAndamento": false}]}
                    """);
            assertThat(json).extractingPath("$.casos[0].fases[*].atual").asArray().containsExactly(true, false, false, false);
            assertThat(json).extractingPath("$.casos[0].fases[*].liberada").asArray().containsExactly(true, false, false, false);
            assertThat(json).extractingPath("$.casos[0].fases[*].concluida").asArray().containsOnly(false);
        });
    }

    @Test
    void abrirDeNovoContinuaAMesmaInvestigacao() {
        String token = cadastrar("Continua");
        consultar(token, "SELECT 1");
        responder(token, RESPOSTAS[0]);
        assertThat(abrirCaso(token, 1)).hasStatusOk();
        assertThat(faseAtual(token)).bodyJson().isLenientlyEqualTo("""
                {"numero": 2, "investigacao": {"tentativa": 1, "consultas": 1}}
                """);
    }

    /** Várias abas abrindo o caso pela primeira vez, juntas: todas entram na mesma investigação. */
    @Test
    void abrirOCasoEmVariasAbasAoMesmoTempoDaAMesmaInvestigacao() throws Exception {
        String token = cadastrarSemAbrir("Muitas Abas");
        assertThat(aoMesmoTempo(6, () -> abrirCaso(token, 1))).containsOnly(200);
        assertThat(tentativas(token)).isEqualTo(1);
        assertThat(faseAtual(token)).bodyJson().isLenientlyEqualTo("""
                {"numero": 1, "investigacao": {"tentativa": 1, "treino": false}}
                """);
    }

    /** Treinar a mesma fase em várias abas, juntas: todas entram no treino, sem erro. */
    @Test
    void treinarEmVariasAbasAoMesmoTempoNaoDaErro() throws Exception {
        String token = cadastrar("Treino em Dobro");
        responder(token, RESPOSTAS[0]);
        assertThat(aoMesmoTempo(4, () -> treinar(token, 1, 1))).containsOnly(201);
        assertThat(faseAtual(token)).bodyJson().isLenientlyEqualTo("""
                {"terminou": false, "numero": 1, "investigacao": {"treino": true}}
                """);
        abrirCaso(token, 1);
        assertThat(faseAtual(token)).bodyJson().isLenientlyEqualTo("""
                {"numero": 2, "investigacao": {"treino": false, "tentativa": 1}}
                """);
    }

    @Test
    void valorQueNaoEhNumeroNoEnderecoDa400ComAExplicacao() {
        assertThat(mvc.get().uri("/ranking?caso=abc")).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().isLenientlyEqualTo("{\"erro\": \"O valor de caso precisa ser um número inteiro.\"}");
        assertThat(mvc.get().uri("/ranking/geral?depois-de=x")).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().isLenientlyEqualTo("{\"erro\": \"O valor de depois-de precisa ser um número inteiro.\"}");
        String token = cadastrarSemAbrir("Digitou Errado");
        assertThat(mvc.post().uri("/casos/um/abrir").header("Authorization", "Bearer " + token))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().isLenientlyEqualTo("{\"erro\": \"O valor de caso precisa ser um número inteiro.\"}");
        assertThat(treinar(token, 1, 99999999999L)).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().isLenientlyEqualTo("{\"erro\": \"O valor de ordem precisa ser um número inteiro.\"}");
    }

    @Test
    void casoQueNaoExisteDa404() {
        String token = cadastrarSemAbrir("Perdido");
        assertThat(abrirCaso(token, 99)).hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson().extractingPath("$.erro").isEqualTo("Esse caso não existe.");
        assertThat(mvc.get().uri("/ranking?caso=99")).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void treinoSoDeFaseResolvidaETerminaNaFaseSemMexerNaInvestigacao() {
        String token = cadastrar("Treinadora");
        assertThat(treinar(token, 1, 1)).hasStatus(HttpStatus.CONFLICT)
                .bodyJson().extractingPath("$.erro").isEqualTo("Você só pode treinar uma fase que já resolveu.");

        responder(token, RESPOSTAS[0]);  // fase 1 resolvida; a investigação está na fase 2
        assertThat(treinar(token, 1, 1)).hasStatus(HttpStatus.CREATED)
                .bodyJson().isLenientlyEqualTo("{\"caso\": 1, \"treino\": true}");
        assertThat(faseAtual(token)).bodyJson().isLenientlyEqualTo("""
                {"terminou": false, "numero": 1, "investigacao": {"treino": true, "consultas": 0, "dicas": 0}}
                """);

        // no treino, a fase resolvida encerra o treino, sem epílogo
        assertThat(responder(token, RESPOSTAS[0])).bodyJson()
                .isLenientlyEqualTo("{\"acertou\": true, \"terminou\": true}");
        assertThat(faseAtual(token)).bodyJson().isLenientlyEqualTo("""
                {"terminou": true, "epilogo": null, "investigacao": {"treino": true}}
                """);

        // a investigação de verdade continua de onde estava
        abrirCaso(token, 1);
        assertThat(faseAtual(token)).bodyJson().isLenientlyEqualTo("""
                {"terminou": false, "numero": 2, "investigacao": {"treino": false, "tentativa": 1}}
                """);
    }

    @Test
    void treinoNaoEntraNoRankingEOGeralJuntaOsCasos() {
        String token = cadastrar("Só Treino Não");
        for (String resposta : RESPOSTAS) {
            responder(token, resposta);
        }
        long antes = total("/ranking?caso=1");
        treinar(token, 1, 2);
        responder(token, RESPOSTAS[1]);
        assertThat(total("/ranking?caso=1")).isEqualTo(antes);
        assertThat(mvc.get().uri("/ranking?caso=1").header("Authorization", "Bearer " + token))
                .bodyJson().isLenientlyEqualTo("{\"caso\": 1, \"voce\": {\"nome\": \"Só Treino Não\", \"tentativa\": 1}}");
        assertThat(mvc.get().uri("/ranking/geral").header("Authorization", "Bearer " + token))
                .hasStatusOk()
                .bodyJson().isLenientlyEqualTo("{\"voce\": {\"nome\": \"Só Treino Não\", \"casos\": 1, \"estrelas\": 3}}");
        assertThat(mapa(token)).bodyJson().isLenientlyEqualTo("""
                {"casos": [{"numero": 1, "resolvido": true, "emAndamento": false, "estrelas": 3,
                            "fases": [{"concluida": true}, {"concluida": true}, {"concluida": true}, {"concluida": true}]},
                           {"numero": 2, "liberado": true, "resolvido": false, "emAndamento": false},
                           {"numero": 3, "liberado": false, "resolvido": false, "emAndamento": false},
                           {"numero": 4, "liberado": false, "resolvido": false, "emAndamento": false},
                           {"numero": 5, "liberado": false, "resolvido": false, "emAndamento": false}]}
                """);
    }

    private MvcTestResult mapa(String token) {
        return mvc.get().uri("/mapa").header("Authorization", "Bearer " + token).exchange();
    }

    private long tentativas(String token) {
        return sistema.sql("""
                        SELECT count(*) FROM tentativas t JOIN jogadores j ON j.id = t.jogador_id WHERE j.token_hash = ?
                        """)
                .params(Sha256.hex(token))
                .query(Long.class)
                .single();
    }

    private MvcTestResult treinar(String token, int caso, long ordem) {
        return mvc.post().uri("/casos/" + caso + "/fases/" + ordem + "/treino").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).exchange();
    }

    private long total(String caminho) {
        MvcTestResult resultado = mvc.get().uri(caminho).exchange();
        return ((Number) JsonPath.read(new String(resultado.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8),
                "$.total")).longValue();
    }
}
