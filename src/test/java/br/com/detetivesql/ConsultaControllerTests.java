package br.com.detetivesql;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** POST /consultas, como a tela vai usar. */
class ConsultaControllerTests extends TesteComBancoDeDados {

    @Autowired
    MockMvcTester mvc;

    @Test
    void devolveColunasELinhas() {
        assertThat(consultar("SELECT nome, funcao FROM pessoas WHERE cracha IN ('BZ-0256', 'BZ-1137') ORDER BY nome"))
                .hasStatusOk()
                .bodyJson().isLenientlyEqualTo("""
                        {"colunas": ["nome", "funcao"],
                         "linhas": [["Murilo Tavares", "participante"], ["Otávio Prates", "mentor"]]}
                        """);
    }

    @Test
    void numerosEBooleanosSaemComoNumerosEBooleanosEDatasComoTexto() {
        assertThat(consultar("""
                SELECT valor, data_hora, valor > 100 AS caro FROM compras
                WHERE produto = 'Suco de maracujá' AND data_hora = '2026-11-13 22:41'
                """))
                .hasStatusOk()
                .bodyJson().isLenientlyEqualTo("""
                        {"colunas": ["valor", "data_hora", "caro"],
                         "linhas": [[12.00, "2026-11-13 22:41:00", false]]}
                        """);
    }

    @Test
    void resultadoGrandeEhCortadoEm200Linhas() {
        assertThat(consultar("SELECT * FROM acessos"))
                .hasStatusOk()
                .bodyJson().satisfies(json -> {
                    assertThat(json).extractingPath("$.linhas").asArray().hasSize(200);
                    assertThat(json).extractingPath("$.cortado").isEqualTo(true);
                });
        // 4,6 milhões de combinações: o banco para de mandar linhas na 201ª
        assertThat(consultar("SELECT a.id, b.id FROM acessos a CROSS JOIN acessos b"))
                .hasStatusOk()
                .bodyJson().extractingPath("$.linhas").asArray().hasSize(200);
    }

    @Test
    void resultadoPequenoNaoEhCortado() {
        assertThat(consultar("SELECT * FROM pessoas"))
                .hasStatusOk()
                .bodyJson().satisfies(json -> {
                    assertThat(json).extractingPath("$.linhas").asArray().hasSize(74);
                    assertThat(json).extractingPath("$.cortado").isEqualTo(false);
                });
    }

    @Test
    void consultaDemoradaEhInterrompida() {
        long inicio = System.nanoTime();
        assertThat(consultar("SELECT pg_sleep(60)"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.erro")
                .isEqualTo("A consulta passou de 5 segundos e foi interrompida.");
        assertThat(Duration.ofNanos(System.nanoTime() - inicio)).isLessThan(Duration.ofSeconds(8));
    }

    @Test
    void valorGiganteEhRecusado() {
        assertThat(consultar("SELECT repeat('x', 50000000)"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.erro").asString().startsWith("O resultado ficou grande demais");
    }

    @Test
    void escritaEhRecusadaPeloBanco() {
        assertThat(consultar("DELETE FROM acessos"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.erro").asString().contains("read-only");
    }

    @Test
    void consultaVaziaEhRecusada() {
        assertThat(consultar("   "))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.erro").isEqualTo("Escreva uma consulta SQL.");
    }

    MvcTestResult consultar(String sql) {
        String corpo = "{\"sql\": \"" + sql.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\"}";
        return mvc.post().uri("/consultas").contentType(MediaType.APPLICATION_JSON).content(corpo).exchange();
    }
}
