package br.com.detetivesql;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.http.HttpStatus;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** A tela do jogo é servida pelo próprio Spring Boot, a partir de src/main/resources/static. */
class PaginaDoJogoTests extends TesteComBancoDeDados {

    @Test
    void enderecoRaizAbreAPaginaDoJogo() {
        assertThat(mvc.get().uri("/")).hasStatusOk().hasForwardedUrl("index.html");
        assertThat(pagina())
                .contains("<meta charset=\"utf-8\">", "Detetive", "Cinco casos esperam", "id=\"form-cadastro\"", "id=\"mapa\"", "js/jogo.js");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/css/base.css", "/css/tema.css", "/css/mapa.css", "/js/jogo.js", "/js/api.js", "/js/terminal.js",
            "/js/resultado.js", "/js/dossie.js", "/js/efeitos.js", "/js/tema.js",
            "/js/dicas.js", "/js/autocompletar.js", "/js/ranking.js", "/js/mapa.js", "/favicon.svg", "/fontes/share-tech-mono.woff2",
            "/fontes/special-elite.woff2"})
    void arquivosDaTelaSaoServidos(String arquivo) {
        // no-cache: o navegador sempre confere se o arquivo mudou, então nunca fica com a versão velha
        assertThat(mvc.get().uri(arquivo)).hasStatusOk().headers().hasValue("Cache-Control", "no-cache");
    }

    @Test
    void visitaRepetidaNaoBaixaDeNovoOQueNaoMudou() {
        MvcTestResult primeira = mvc.get().uri("/css/tema.css").exchange();
        String ultimaMudanca = primeira.getResponse().getHeader("Last-Modified");
        assertThat(ultimaMudanca).isNotBlank();
        assertThat(mvc.get().uri("/css/tema.css").header("If-Modified-Since", ultimaMudanca))
                .hasStatus(HttpStatus.NOT_MODIFIED);
    }

    /** Todo módulo do jogo é pedido de uma vez pelo index.html (modulepreload), sem esperar um pelo outro. */
    @Test
    void todoModuloDoJogoEPreCarregado() throws IOException {
        var preCarregados = Pattern.compile("<link rel=\"modulepreload\" href=\"(js/[^\"]+)\">").matcher(pagina())
                .results().map(achado -> achado.group(1)).toList();
        try (Stream<Path> modulos = Files.list(Path.of("src/main/resources/static/js"))) {
            assertThat(preCarregados).containsExactlyInAnyOrderElementsOf(
                    modulos.map(modulo -> "js/" + modulo.getFileName()).toList());
        }
    }

    private String pagina() {
        MvcTestResult pagina = mvc.get().uri("/index.html").exchange();
        assertThat(pagina).hasStatusOk();
        // O HTML declara <meta charset="utf-8">: é assim que o navegador lê
        return new String(pagina.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
    }
}
