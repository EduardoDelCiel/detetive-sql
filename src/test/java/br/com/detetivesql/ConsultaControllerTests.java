package br.com.detetivesql;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import org.springframework.http.HttpStatus;

/** POST /consultas, como a tela vai usar. */
class ConsultaControllerTests extends TesteComBancoDeDados {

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
    void escritaEhRecusadaAntesDeChegarAoBanco() {
        assertThat(consultar("DELETE FROM acessos"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.erro")
                .isEqualTo("Só consultas de leitura são aceitas: comece com SELECT ou WITH.");
    }

    @Test
    void escritaEscondidaNumWithEhRecusadaPeloBanco() {
        assertThat(consultar("WITH apagados AS (DELETE FROM acessos RETURNING *) SELECT count(*) FROM apagados"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.erro")
                .isEqualTo("O banco do caso é somente leitura: não dá para alterar dados.");
    }

    @ParameterizedTest
    @ValueSource(strings = {"SELECT 1; SELECT 2", "SELECT 1; DROP TABLE pessoas", "SELECT 1;\n\nDELETE FROM acessos;"})
    void doisComandosJuntosSaoRecusados(String sql) {
        assertThat(consultar(sql))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.erro").isEqualTo("Envie um comando por vez.");
    }

    @ParameterizedTest
    @ValueSource(strings = {"SELECT 1;", "SELECT ';' AS x", "SELECT 1 -- ; DROP TABLE pessoas", "SELECT $$;$$ AS x"})
    void pontoEVirgulaNoFimOuDentroDeTextoNaoAtrapalha(String sql) {
        assertThat(consultar(sql)).hasStatusOk();
    }

    @ParameterizedTest
    @MethodSource("errosComuns")
    void errosViramMensagensClaras(String sql, String mensagem) {
        assertThat(consultar(sql))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.erro").isEqualTo(mensagem);
    }

    static Stream<Arguments> errosComuns() {
        return Stream.of(
                Arguments.of("SELECT nome FROM pessoas WHERE",
                        "A consulta acabou antes da hora: está faltando alguma coisa no fim."),
                Arguments.of("SELECT nome FORM pessoas", "Erro de sintaxe perto de \"pessoas\" (caractere 18). "
                        + "Você quis dizer FROM no lugar de \"FORM\"?"),
                Arguments.of("SLECT * FROM acessos", "Só consultas de leitura são aceitas: comece com SELECT ou WITH. "
                        + "Você quis dizer SELECT no lugar de \"SLECT\"?"),
                Arguments.of("SELECT * FROM acessos WHRE resultado = 'negado'", "Erro de sintaxe perto de \"resultado\" "
                        + "(caractere 28). Você quis dizer WHERE no lugar de \"WHRE\"?"),
                Arguments.of("SELECT * FROM acessos ODER BY data_hora", "Erro de sintaxe perto de \"BY\" (caractere 28). "
                        + "Você quis dizer ORDER no lugar de \"ODER\"?"),
                Arguments.of("SELECT DISTINC local FROM acessos",
                        "A coluna \"distinc\" não existe. Você quis dizer DISTINCT?"),
                Arguments.of("SELECT * FROM acessos WHERE local = \"Sala do Troféu\"",
                        "Textos vão entre aspas simples: escreva 'Sala do Troféu' no lugar de \"Sala do Troféu\". "
                        + "Com aspas duplas, o banco procura uma coluna com esse nome."),
                Arguments.of("SELECT * FROM acessos WHERE resultado = \"liberado\"",
                        "Textos vão entre aspas simples: escreva 'liberado' no lugar de \"liberado\". "
                        + "Com aspas duplas, o banco procura uma coluna com esse nome."),
                Arguments.of("SELECT * FROM acessos WHERE resultado = negado",
                        "A coluna \"negado\" não existe. Se era um texto, escreva entre aspas simples: 'negado'."),
                Arguments.of("SELECT * FROM suspeitos", "A tabela \"suspeitos\" não existe. "
                        + "As tabelas do caso são pessoas, acessos, depoimentos e compras."),
                Arguments.of("SELECT * FROM acesso", "A tabela \"acesso\" não existe. Você quis dizer acessos? "
                        + "As tabelas do caso são pessoas, acessos, depoimentos e compras."),
                Arguments.of("SELECT nomee FROM pessoas",
                        "A coluna \"nomee\" não existe. Você quis dizer \"pessoas.nome\"?"),
                Arguments.of("SELECT id FROM pessoas p JOIN compras c ON c.pessoa_id = p.id",
                        "A coluna \"id\" existe em mais de uma tabela. Diga de qual ela é, como p.id."),
                Arguments.of("SELECT nome, count(*) FROM pessoas", "A coluna \"pessoas.nome\" precisa estar no "
                        + "GROUP BY ou dentro de uma função como COUNT ou MAX."),
                Arguments.of("SELECT nome FROM pessoas WHERE id = (SELECT pessoa_id FROM compras)",
                        "A subconsulta devolveu mais de uma linha. Troque o = por IN."),
                Arguments.of("SELECT * FROM pessoas WHERE id = 'abc'",
                        "O valor \"abc\" não serve para o tipo integer."),
                Arguments.of("SELECT * FROM acessos WHERE data_hora = 'ontem'",
                        "O valor \"ontem\" não serve para o tipo timestamp."),
                Arguments.of("SELECT * FROM pessoas WHERE id = now()", "Não dá para comparar esses tipos "
                        + "(integer = timestamp with time zone). Confira as aspas ou converta o valor, "
                        + "como '2026-11-13'::date."),
                Arguments.of("SELECT 1 / 0", "Divisão por zero."),
                Arguments.of("SELECT * FROM flyway_schema_history",
                        "Você não tem acesso a isso. Só as tabelas do caso podem ser consultadas."));
    }

    @Test
    void consultaVaziaEhRecusada() {
        assertThat(consultar("   "))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.erro").isEqualTo("Escreva uma consulta SQL.");
    }
}
