package br.com.detetivesql;

import static org.assertj.core.api.Assertions.assertThat;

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
