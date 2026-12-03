package br.com.detetivesql;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;

/** POST /jogadores e o registro das consultas de cada jogador. */
class JogadorControllerTests extends TesteComBancoDeDados {

    @Autowired
    JdbcClient sistema;

    @Test
    void cadastroDevolveUmTokenEOJogadorComecaNaFase1() {
        String token = cadastrar("  Ana   Detetive ");
        assertThat(token).hasSizeGreaterThanOrEqualTo(40);
        assertThat(sistema.sql("""
                        SELECT j.nome || ' está na fase ' || p.fase
                        FROM jogadores j JOIN progresso p ON p.jogador_id = j.id
                        WHERE j.token_hash = ? AND p.concluida_em IS NULL
                        """)
                .params(Sha256.hex(token))
                .query(String.class)
                .single())
                .isEqualTo("Ana Detetive está na fase 1");
    }

    @Test
    void oBancoGuardaSoOHashDoToken() {
        String token = cadastrar("Bruno Detetive");
        assertThat(contar("SELECT count(*) FROM jogadores WHERE token_hash = ?", token)).isZero();
        assertThat(contar("SELECT count(*) FROM jogadores WHERE token_hash = ?", Sha256.hex(token))).isOne();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "<script>alert(1)</script>", "Um nome comprido demais para o ranking"})
    void nomeInvalidoEhRecusado(String nome) {
        assertThat(mvc.post().uri("/jogadores").contentType(MediaType.APPLICATION_JSON).content(json("nome", nome)))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.erro").asString().startsWith("O nome precisa ter de 1 a 30 caracteres");
    }

    @Test
    void corpoQueNaoEhJsonEhRecusado() {
        assertThat(mvc.post().uri("/jogadores").contentType(MediaType.APPLICATION_JSON).content("{nome"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.erro").isEqualTo("O corpo do pedido precisa ser um JSON válido.");
    }

    @Test
    void consultaSemTokenOuComTokenInvalidoEhRecusada() {
        assertThat(mvc.post().uri("/consultas").contentType(MediaType.APPLICATION_JSON).content(json("sql", "SELECT 1")))
                .hasStatus(HttpStatus.UNAUTHORIZED)
                .bodyJson().extractingPath("$.erro")
                .isEqualTo("Mande o token do jogador no cabeçalho Authorization: Bearer <token>.");
        assertThat(consultar("token-inventado", "SELECT 1"))
                .hasStatus(HttpStatus.UNAUTHORIZED)
                .bodyJson().extractingPath("$.erro").isEqualTo("Token inválido. Cadastre o jogador em POST /jogadores.");
    }

    @Test
    void cadaConsultaFicaLigadaAoJogador() {
        String token = cadastrar("Carla Detetive");
        consultar(token, "SELECT count(*) FROM pessoas");
        consultar(token, "SELECT nomee FROM pessoas");
        assertThat(sistema.sql("""
                        SELECT c.fase || ' | ' || c.comando || ' | ' || c.deu_certo || ' | '
                               || coalesce(c.linhas::text, '-') || ' | ' || coalesce(c.erro, '-')
                        FROM consultas c JOIN jogadores j ON j.id = c.jogador_id
                        WHERE j.token_hash = ?
                        ORDER BY c.id
                        """)
                .params(Sha256.hex(token))
                .query(String.class)
                .list())
                .containsExactly(
                        "1 | SELECT count(*) FROM pessoas | true | 1 | -",
                        "1 | SELECT nomee FROM pessoas | false | - | "
                                + "A coluna \"nomee\" não existe. Você quis dizer \"pessoas.nome\"?");
    }

    private int contar(String sql, String valor) {
        return sistema.sql(sql).params(valor).query(Integer.class).single();
    }
}
