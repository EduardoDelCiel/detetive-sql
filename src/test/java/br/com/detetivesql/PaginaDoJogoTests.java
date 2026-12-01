package br.com.detetivesql;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** A tela do jogo é servida pelo próprio Spring Boot, a partir de src/main/resources/static. */
class PaginaDoJogoTests extends TesteComBancoDeDados {

    @Test
    void enderecoRaizAbreAPaginaDoJogo() {
        assertThat(mvc.get().uri("/")).hasStatusOk().hasForwardedUrl("index.html");
        MvcTestResult pagina = mvc.get().uri("/index.html").exchange();
        assertThat(pagina).hasStatusOk();
        // O HTML declara <meta charset="utf-8">: é assim que o navegador lê
        assertThat(new String(pagina.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8))
                .contains("<meta charset=\"utf-8\">", "Detetive", "O sumiço do troféu", "id=\"form-cadastro\"", "js/jogo.js");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/css/base.css", "/css/tema.css", "/js/jogo.js", "/js/api.js", "/js/terminal.js",
            "/js/resultado.js", "/js/dossie.js", "/js/efeitos.js", "/js/tema.js",
            "/js/dicas.js", "/js/autocompletar.js", "/favicon.svg", "/fontes/share-tech-mono.woff2",
            "/fontes/special-elite.woff2"})
    void arquivosDaTelaSaoServidos(String arquivo) {
        assertThat(mvc.get().uri(arquivo)).hasStatusOk();
    }
}
