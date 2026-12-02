package br.com.detetivesql;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;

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
    void respostaVaziaOuSemTokenEhRecusada() {
        assertThat(responder(token(), "  "))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.erro").isEqualTo("Escreva uma resposta.");
        assertThat(mvc.post().uri("/respostas").contentType(MediaType.APPLICATION_JSON)
                .content(json("resposta", "Murilo Tavares")))
                .hasStatus(HttpStatus.UNAUTHORIZED);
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
