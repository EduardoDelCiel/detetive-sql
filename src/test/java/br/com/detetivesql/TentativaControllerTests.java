package br.com.detetivesql;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * POST /tentativas: quem resolveu o caso começa de novo da fase 1, com o
 * relógio, as consultas, as dicas e os erros zerados. A tentativa anterior
 * continua valendo no ranking até a nova ser melhor.
 */
class TentativaControllerTests extends TesteComBancoDeDados {

    private static final String[] RESPOSTAS = {
            "BZ-0001, BZ-0256, BZ-0315, BZ-0777",
            "Otávio Prates",
            "Diego Fontes, Murilo Tavares, Renata Kobayashi",
            "Murilo Tavares" };

    @Test
    void quemResolveuComecaDeNovoDaFase1ComTudoZerado() {
        String token = cadastrar("Revanche");
        consultar(token, "SELECT 1");
        responder(token, "BZ-0190");  // crachá errado: conta como erro
        abrirDica(token, 1);
        resolverOCaso(token);
        assertThat(faseAtual(token)).bodyJson().isLenientlyEqualTo("""
                {"terminou": true, "investigacao": {"tentativa": 1, "consultas": 1, "dicas": 1, "erros": 1, "estrelas": 2}}
                """);

        assertThat(tentarDeNovo(token)).hasStatus(HttpStatus.CREATED).bodyJson().isLenientlyEqualTo("{\"numero\": 2}");

        assertThat(faseAtual(token)).hasStatusOk().bodyJson().satisfies(json -> {
            assertThat(json).isLenientlyEqualTo("""
                    {"terminou": false, "numero": 1, "dicas": [], "epilogo": null,
                     "investigacao": {"agente": "Revanche", "tentativa": 2, "terminouEm": null,
                                      "consultas": 0, "dicas": 0, "dicasDaResposta": 0, "erros": 0}}
                    """);
            assertThat(json).extractingPath("$.investigacao.segundos").asNumber().satisfies(
                    segundos -> assertThat(segundos.longValue()).isLessThan(60));
        });
    }

    @Test
    void aNovaTentativaTemAsPropriasConsultasDicasERespostas() {
        String token = cadastrar("Segunda Chance");
        resolverOCaso(token);
        tentarDeNovo(token);

        consultar(token, "SELECT 1");
        consultar(token, "SELECT 2");
        abrirDica(token, 1);
        responder(token, "BZ-0190");
        assertThat(faseAtual(token)).bodyJson().isLenientlyEqualTo("""
                {"investigacao": {"tentativa": 2, "consultas": 2, "dicas": 1, "erros": 1}}
                """);
        // a dica aberta na tentativa 2 aparece na fase, e as respostas voltam a valer
        assertThat(faseAtual(token)).bodyJson().extractingPath("$.dicas[*].numero").asArray().containsExactly(1);
        assertThat(responder(token, RESPOSTAS[0])).bodyJson()
                .isLenientlyEqualTo("{\"acertou\": true, \"terminou\": false}");
    }

    @Test
    void quemAindaEstaInvestigandoNaoComecaOutraTentativa() {
        String token = cadastrar("Apressado");
        assertThat(tentarDeNovo(token))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson().extractingPath("$.erro")
                .isEqualTo("Você já está investigando este caso: termine esta tentativa antes de começar outra.");

        resolverOCaso(token);
        assertThat(tentarDeNovo(token)).hasStatus(HttpStatus.CREATED);
        // pedir de novo, com a tentativa 2 em andamento, não cria a 3
        assertThat(tentarDeNovo(token)).hasStatus(HttpStatus.CONFLICT);
        assertThat(faseAtual(token)).bodyJson().extractingPath("$.investigacao.tentativa").isEqualTo(2);
    }

    @Test
    void consultasFeitasDepoisDeResolverNaoContam() {
        String token = cadastrar("Curioso");
        consultar(token, "SELECT 1");
        resolverOCaso(token);
        assertThat(consultar(token, "SELECT 2")).hasStatusOk();  // dá para explorar depois do fim
        assertThat(faseAtual(token)).bodyJson().extractingPath("$.investigacao.consultas").isEqualTo(1);
    }

    @Test
    void semTokenNaoHaNovaTentativa() {
        assertThat(mvc.post().uri("/tentativas")).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    /** Várias abas pedindo uma nova tentativa ao mesmo tempo: só uma começa, e as outras ouvem que já começou. */
    @Test
    void tentarDeNovoEmVariasAbasAoMesmoTempoComecaUmaTentativaSo() throws Exception {
        String token = cadastrar("Pressa");
        resolverOCaso(token);
        List<Integer> status = aoMesmoTempo(4, () -> tentarDeNovo(token));
        assertThat(status).containsOnly(201, 409);
        assertThat(status).filteredOn(codigo -> codigo == 201).hasSize(1);
        assertThat(faseAtual(token)).bodyJson()
                .isLenientlyEqualTo("{\"terminou\": false, \"numero\": 1, \"investigacao\": {\"tentativa\": 2}}");
    }

    private void resolverOCaso(String token) {
        for (String resposta : RESPOSTAS) {
            assertThat(responder(token, resposta)).bodyJson().extractingPath("$.acertou").isEqualTo(true);
        }
    }

    private MvcTestResult tentarDeNovo(String token) {
        return mvc.post().uri("/tentativas").header("Authorization", "Bearer " + token).exchange();
    }

    private MvcTestResult abrirDica(String token, int numero) {
        MvcTestResult resultado = mvc.post().uri("/dicas").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"numero\": " + numero + "}").exchange();
        assertThat(resultado).hasStatusOk();
        return resultado;
    }
}
