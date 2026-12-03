package br.com.detetivesql;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.List;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** POST /dicas: as 4 dicas de cada fase abrem em ordem, e a última leva à resposta. */
class DicaControllerTests extends TesteComBancoDeDados {

    private static final List<String> SUSPEITOS = List.of("Diego Fontes", "Murilo Tavares", "Renata Kobayashi");

    @Autowired
    JdbcClient sistema;

    @Test
    void jogadorNovoAindaNaoAbriuDica() {
        assertThat(faseAtual(token())).bodyJson()
                .isLenientlyEqualTo("{\"dicas\": [], \"totalDeDicas\": 4, \"investigacao\": {\"dicas\": 0}}");
    }

    @Test
    void asDicasAbremEmOrdemSemPular() {
        assertThat(abrirDica(token(), 1)).hasStatusOk().bodyJson().extractingPath("$.numero").isEqualTo(1);
        assertThat(abrirDica(token(), 3)).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().isLenientlyEqualTo("{\"erro\": \"Abra as dicas em ordem: a próxima é a dica 2.\"}");
        assertThat(abrirDica(token(), 2)).hasStatusOk();
        assertThat(faseAtual(token())).bodyJson().satisfies(json -> {
            assertThat(json).extractingPath("$.dicas[*].numero").asArray().containsExactly(1, 2);
            assertThat(json).extractingPath("$.dicas[0].texto").asString().contains("acessos");
            assertThat(json).extractingPath("$.investigacao.dicas").isEqualTo(2);
        });
    }

    @Test
    void abrirDeNovoDevolveAMesmaDicaSemContarOutraVez() {
        String token = cadastrar("Detetive Repetido");
        String primeira = corpo(abrirDica(token, 1));
        assertThat(corpo(abrirDica(token, 1))).isEqualTo(primeira);
        assertThat(sistema.sql("""
                        SELECT count(*) FROM dicas_abertas
                        WHERE jogador_id = (SELECT id FROM jogadores WHERE token_hash = ?)
                        """)
                .params(Sha256.hex(token)).query(Integer.class).single()).isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 5, -1})
    void soExistemQuatroDicasPorFase(int numero) {
        assertThat(abrirDica(token(), numero)).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().isLenientlyEqualTo("{\"erro\": \"Cada fase tem 4 dicas: escolha uma de 1 a 4.\"}");
    }

    /** A dica pedida numa aba antiga não abre nem conta na fase nova. */
    @Test
    void dicaDeOutraFaseVoltaCom409ENaoAbre() {
        String token = cadastrar("Detetive da Aba Antiga");
        assertThat(abrirDicaNaFase(token, 1, 1, 2)).hasStatus(HttpStatus.CONFLICT)
                .bodyJson().extractingPath("$.erro")
                .isEqualTo("Você está na fase 1 do caso 1: essa dica era de outra fase e não foi aberta.");
        assertThat(abrirDicaNaFase(token, 1, 2, 1)).hasStatus(HttpStatus.CONFLICT);
        assertThat(faseAtual(token)).bodyJson()
                .isLenientlyEqualTo("{\"dicas\": [], \"investigacao\": {\"dicas\": 0}}");

        assertThat(abrirDicaNaFase(token, 1, 1, 1)).hasStatusOk().bodyJson().extractingPath("$.numero").isEqualTo(1);
    }

    @Test
    void pedidoSemNumeroERecusado() {
        assertThat(mvc.post().uri("/dicas").header("Authorization", "Bearer " + token())
                .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().isLenientlyEqualTo("{\"erro\": \"Diga qual dica quer abrir.\"}");
    }

    @Test
    void semTokenNaoHaDica() {
        assertThat(mvc.post().uri("/dicas").contentType(MediaType.APPLICATION_JSON).content("{\"numero\": 1}"))
                .hasStatus(HttpStatus.UNAUTHORIZED);
    }

    /**
     * Joga o caso inteiro só com as dicas: todo SQL de dica roda no banco do
     * caso, as dicas 1 a 3 não entregam a resposta, e a consulta da dica 4
     * chega à resposta que o texto dela mostra, que o jogo aceita.
     */
    @Test
    void aDica4DeCadaFaseLevaAResposta() {
        String token = cadastrar("Detetive das Dicas");
        for (int fase = 1; fase <= 4; fase++) {
            for (int numero = 1; numero <= 4; numero++) {
                MvcTestResult dica = abrirDica(token, numero);
                assertThat(dica).hasStatusOk();
                String texto = JsonPath.read(corpo(dica), "$.texto");
                String consulta = JsonPath.read(corpo(dica), "$.consulta");
                List<String> valores = consulta == null ? List.of() : primeiraColuna(consultar(token, consulta));
                if (numero < 4) {
                    assertThat(texto).as("dica %d da fase %d", numero, fase).doesNotContain("Resposta");
                    continue;
                }
                boolean emLista = sistema.sql("SELECT resposta_lista FROM fases WHERE numero = ?")
                        .params(fase).query(Boolean.class).single();
                List<String> resposta = emLista ? valores : valores.subList(0, 1);
                assertThat(texto).startsWith("Resposta: ").contains(resposta);
                assertThat(responder(token, String.join(", ", resposta)))
                        .bodyJson().extractingPath("$.acertou").isEqualTo(true);
            }
        }
        assertThat(abrirDica(token, 1)).hasStatus(HttpStatus.CONFLICT);
        assertThat(faseAtual(token)).bodyJson()
                .isLenientlyEqualTo("{\"terminou\": true, \"dicas\": [], \"investigacao\": {\"dicas\": 16}}");
    }

    /** As dicas 3 mostram as armadilhas que o texto delas descreve. */
    @Test
    void asConsultasDasDicasMostramAsArmadilhas() {
        String token = cadastrar("Detetive Desconfiado");
        String barrados = consultaDaDica(token, 3);
        assertThat(primeiraColuna(consultar(token, barrados))).as("fase 1: quem foi barrado também aparece")
                .hasSizeGreaterThan(4);

        avancarAte(token, 4);
        String todoMundo = consultaDaDica(token, 3);
        assertThat(primeiraColuna(consultar(token, todoMundo)).getFirst()).as("fase 4: o primeiro não é suspeito")
                .isNotIn(SUSPEITOS);
    }

    private String consultaDaDica(String token, int numero) {
        for (int anterior = 1; anterior < numero; anterior++) {
            abrirDica(token, anterior);
        }
        return JsonPath.read(corpo(abrirDica(token, numero)), "$.consulta");
    }

    /** Simula o jogador concluindo as fases anteriores, direto no banco. */
    private void avancarAte(String token, int fase) {
        long id = sistema.sql("SELECT id FROM jogadores WHERE token_hash = ?").params(Sha256.hex(token))
                .query(Long.class).single();
        for (int anterior = 1; anterior < fase; anterior++) {
            sistema.sql("UPDATE progresso SET concluida_em = now() WHERE jogador_id = ? AND fase = ?")
                    .params(id, anterior).update();
            sistema.sql("INSERT INTO progresso (jogador_id, tentativa, fase) VALUES (?, 1, ?)")
                    .params(id, anterior + 1).update();
        }
    }

    private MvcTestResult abrirDica(String token, int numero) {
        return mvc.post().uri("/dicas").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content("{\"numero\": " + numero + "}").exchange();
    }

    private MvcTestResult abrirDicaNaFase(String token, int numero, int caso, int fase) {
        return mvc.post().uri("/dicas").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"numero\": " + numero + ", \"caso\": " + caso + ", \"fase\": " + fase + "}").exchange();
    }

    private static String corpo(MvcTestResult resultado) {
        return new String(resultado.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
    }

    private static List<String> primeiraColuna(MvcTestResult resultado) {
        assertThat(resultado).hasStatusOk();
        List<Object> valores = JsonPath.read(corpo(resultado), "$.linhas[*][0]");
        return valores.stream().map(String::valueOf).toList();
    }
}
