package br.com.detetivesql;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** POST /respostas: acerto avança, erro mantém a fase e o fim grava o horário. */
class RespostaControllerTests extends TesteComBancoDeDados {

    @Autowired
    JdbcClient sistema;

    @Test
    void respostaErradaMantemAFase() {
        assertThat(responder(token(), "BZ-0190"))
                .hasStatusOk()
                .bodyJson().isLenientlyEqualTo("{\"acertou\": false, \"terminou\": false}");
        assertThat(faseAtual(token())).bodyJson().extractingPath("$.numero").isEqualTo(1);
    }

    @Test
    void respostaCertaLiberaAProximaFase() {
        assertThat(responder(token(), "bz-0777, BZ-0001; 0256, BZ-0315"))
                .hasStatusOk()
                .bodyJson().isLenientlyEqualTo("{\"acertou\": true, \"terminou\": false}");
        assertThat(faseAtual(token())).bodyJson().extractingPath("$.numero").isEqualTo(2);
    }

    @Test
    void aUltimaRespostaCertaTerminaOCasoEGravaOHorario() {
        responder(token(), "BZ-0001, BZ-0256, BZ-0315, BZ-0777");
        responder(token(), "Otávio Prates");
        responder(token(), "Diego Fontes, Murilo Tavares, Renata Kobayashi");
        assertThat(terminouEm(token())).isEmpty();

        assertThat(responder(token(), "Murilo Tavares"))
                .hasStatusOk()
                .bodyJson().isLenientlyEqualTo("{\"acertou\": true, \"terminou\": true}");
        assertThat(terminouEm(token())).isPresent();
        assertThat(responder(token(), "Murilo Tavares"))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson().extractingPath("$.erro").isEqualTo("Você já resolveu o caso.");
    }

    @Test
    void todaRespostaFicaRegistrada() {
        responder(token(), "BZ-0190");
        responder(token(), "BZ-0001, BZ-0256, BZ-0315, BZ-0777");
        assertThat(sistema.sql("""
                        SELECT r.fase || ' | ' || r.resposta || ' | ' || r.acertou
                        FROM respostas r JOIN jogadores j ON j.id = r.jogador_id
                        WHERE j.token_hash = ?
                        ORDER BY r.id
                        """)
                .params(Sha256.hex(token()))
                .query(String.class)
                .list())
                .containsExactly("1 | BZ-0190 | false", "1 | BZ-0001, BZ-0256, BZ-0315, BZ-0777 | true");
    }

    @Test
    void respostaNoFormatoErradoExplicaOQueAFasePedeENaoContaComoErro() {
        // fase 1 pede crachás
        assertThat(responder(token(), "Otávio Prates"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.erro")
                .isEqualTo("Esta fase pede códigos de crachá, como BZ-0123, separados por vírgula.");
        // os crachás valem sem o BZ- e com pontuação nas pontas
        assertThat(responder(token(), "0001, 0256; bz 0315, BZ-0777.")).bodyJson().extractingPath("$.acertou").isEqualTo(true);

        // fase 2 pede o nome de uma pessoa só
        assertThat(responder(token(), "BZ-0256")).hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.erro")
                .isEqualTo("Esta fase pede nomes de pessoas, não crachás. Escreva o nome completo, como aparece "
                        + "na tabela pessoas.");
        assertThat(responder(token(), "Otávio")).hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.erro")
                .isEqualTo("Escreva o nome completo, com sobrenome, como aparece na tabela pessoas "
                        + "(por exemplo, Fulano de Tal).");
        assertThat(responder(token(), "Otávio Prates, Heitor Vasconcelos")).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.erro").isEqualTo("Esta fase tem uma resposta só: mande o nome de uma pessoa.");
        assertThat(responder(token(), "otavio  prates")).bodyJson().extractingPath("$.acertou").isEqualTo(true);

        // fase 3 pede nomes completos
        assertThat(responder(token(), "Diego, Murilo, Renata")).hasStatus(HttpStatus.BAD_REQUEST);

        // nada disso foi gravado nem conta como erro
        assertThat(faseAtual(token())).bodyJson().isLenientlyEqualTo("{\"numero\": 3, \"investigacao\": {\"erros\": 0}}");
        assertThat(sistema.sql("""
                        SELECT count(*) FROM respostas r JOIN jogadores j ON j.id = r.jogador_id WHERE j.token_hash = ?
                        """)
                .params(Sha256.hex(token()))
                .query(Long.class)
                .single()).isEqualTo(2);
    }

    @Test
    void crachaComEspacosAMaisValeComoNaConferencia() {
        String token = cadastrar("Detetive dos Espaços");
        assertThat(responder(token, "bz   0001,  BZ  0256 ; 0315, bz-0777")).hasStatusOk()
                .bodyJson().isLenientlyEqualTo("{\"acertou\": true, \"terminou\": false}");
    }

    /** Uma aba antiga, ou um clique que chega atrasado: a resposta não conta contra a fase nova. */
    @Test
    void respostaDeOutraFaseVoltaCom409ENaoEhConferida() {
        String token = cadastrar("Detetive de Duas Abas");
        String crachas = "BZ-0001, BZ-0256, BZ-0315, BZ-0777";
        assertThat(responderNaFase(token, crachas, 1, 1)).hasStatusOk()
                .bodyJson().isLenientlyEqualTo("{\"acertou\": true, \"terminou\": false}");

        assertThat(responderNaFase(token, crachas, 1, 1)).hasStatus(HttpStatus.CONFLICT)
                .bodyJson().extractingPath("$.erro")
                .isEqualTo("Você está na fase 2 do caso 1: essa resposta era de outra fase e não foi conferida.");
        assertThat(responderNaFase(token, "Otávio Prates", 2, 2)).hasStatus(HttpStatus.CONFLICT);

        assertThat(responderNaFase(token, "Otávio Prates", 1, 2)).hasStatusOk()
                .bodyJson().isLenientlyEqualTo("{\"acertou\": true, \"terminou\": false}");
        assertThat(faseAtual(token)).bodyJson().isLenientlyEqualTo("{\"numero\": 3, \"investigacao\": {\"erros\": 0}}");
        assertThat(sistema.sql("""
                        SELECT count(*) FROM respostas r JOIN jogadores j ON j.id = r.jogador_id WHERE j.token_hash = ?
                        """)
                .params(Sha256.hex(token))
                .query(Long.class)
                .single()).isEqualTo(2);
    }

    @Test
    void respostaVaziaOuSemTokenEhRecusada() {
        assertThat(responder(token(), "  "))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.erro").isEqualTo("Escreva uma resposta.");
        assertThat(mvc.post().uri("/respostas").contentType(MediaType.APPLICATION_JSON)
                .content(json("resposta", "Murilo Tavares")))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    private MvcTestResult responderNaFase(String token, String resposta, int caso, int fase) {
        return mvc.post().uri("/respostas").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"resposta\": \"" + resposta + "\", \"caso\": " + caso + ", \"fase\": " + fase + "}")
                .exchange();
    }

    private Optional<OffsetDateTime> terminouEm(String token) {
        return sistema.sql("""
                        SELECT t.terminou_em FROM tentativas t JOIN jogadores j ON j.id = t.jogador_id
                        WHERE j.token_hash = ? ORDER BY t.numero DESC LIMIT 1
                        """)
                .params(Sha256.hex(token))
                .query((linha, numero) -> Optional.ofNullable(linha.getObject("terminou_em", OffsetDateTime.class)))
                .single();
    }
}
