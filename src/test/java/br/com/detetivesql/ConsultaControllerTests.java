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
                Arguments.of("SELECT nome FROM pessoas WHERE MAX(id) > 1", "COUNT, MAX e as outras funções que "
                        + "resumem várias linhas não podem ficar no WHERE: ele olha uma linha por vez. Para filtrar "
                        + "grupos, use o HAVING depois do GROUP BY. Para comparar com um MAX, calcule o MAX antes, "
                        + "num WITH ou numa subconsulta."),
                Arguments.of("SELECT MAX(LAG(id) OVER (ORDER BY id)) FROM pessoas", "Uma função como MAX ou COUNT "
                        + "não pode ter um LAG ou um ROW_NUMBER dentro. Calcule a função com OVER num WITH e use o "
                        + "MAX ou o COUNT na consulta principal."),
                Arguments.of("SELECT COUNT(MAX(id)) FROM pessoas", "Uma função como COUNT ou MAX não pode ficar "
                        + "dentro de outra. Calcule a de dentro num WITH e use a de fora na consulta principal."),
                Arguments.of("SELECT nome FROM pessoas WHERE ROW_NUMBER() OVER (ORDER BY nome) = 1",
                        "ROW_NUMBER, LAG e as outras funções com OVER não podem ficar no WHERE: elas são calculadas "
                        + "depois dele. Calcule a função num WITH, com um apelido (AS), e filtre por esse apelido "
                        + "na consulta principal."),
                Arguments.of("SELECT local FROM acessos GROUP BY local HAVING ROW_NUMBER() OVER () = 1",
                        "ROW_NUMBER, LAG e as outras funções com OVER não podem ficar no HAVING: elas são calculadas "
                        + "depois dele. Calcule a função num WITH, com um apelido (AS), e filtre por esse apelido "
                        + "na consulta principal."),
                Arguments.of("SELECT LAG(data_hora) FROM acessos", "O LAG precisa do OVER, que diz em que ordem ler "
                        + "as linhas: LAG(coluna) OVER (ORDER BY data_hora)."),
                Arguments.of("SELECT ROW_NUMBER() FROM pessoas", "O ROW_NUMBER precisa do OVER, que diz em que ordem "
                        + "ler as linhas: ROW_NUMBER() OVER (ORDER BY data_hora)."),
                Arguments.of("SELECT nome, ROW_NUMBER() OVER (ORDER BY nome) AS posicao FROM pessoas WHERE posicao = 1",
                        "A coluna \"posicao\" é um apelido criado com AS. O WHERE não enxerga os apelidos do SELECT "
                        + "da mesma consulta, porque roda antes dele. Ponha a consulta num WITH e use o apelido na "
                        + "consulta principal, que lê o WITH no FROM."),
                Arguments.of("SELECT local, count(*) AS total FROM acessos GROUP BY local HAVING total > 1",
                        "A coluna \"total\" é um apelido criado com AS. O HAVING não enxerga os apelidos do SELECT "
                        + "da mesma consulta, porque roda antes dele. Ponha a consulta num WITH e use o apelido na "
                        + "consulta principal, que lê o WITH no FROM."),
                Arguments.of("SELECT a.data_hora AS hora FROM acessos a JOIN compras c ON c.data_hora > hora",
                        "A coluna \"hora\" é um apelido criado com AS. O ON do JOIN não enxerga os apelidos do SELECT "
                        + "da mesma consulta, porque roda antes dele. Ponha a consulta num WITH e use o apelido na "
                        + "consulta principal, que lê o WITH no FROM."),
                Arguments.of("SELECT valor AS v, v * 2 FROM compras", "A coluna \"v\" é um apelido criado com AS, e "
                        + "o apelido só existe no resultado do SELECT. Ponha a consulta num WITH e use o apelido na "
                        + "consulta principal, que lê o WITH no FROM."),
                // Uma coluna que não existe, com o mesmo nome do apelido criado depois dela, não é apelido
                Arguments.of("SELECT nome AS nome FROM acessos",
                        "A coluna \"nome\" não existe. Se era um texto, escreva entre aspas simples: 'nome'."),
                Arguments.of("SELECT data_hora + INTERVAL 30 minutes FROM acessos", "Erro de sintaxe perto de \"30\" "
                        + "(caractere 29). O tempo do INTERVAL vai entre aspas simples: INTERVAL '30 minutes'."),
                Arguments.of("SELECT data_hora + INTERVAL '30 minutos' FROM acessos", "O valor \"30 minutos\" não "
                        + "serve para o tipo interval. Escreva o tempo em inglês, como '30 minutes', '1 hour' ou "
                        + "'2 days'."),
                Arguments.of("SELECT * FROM acessos WHERE data_hora > '22:30'", "O valor \"22:30\" não serve para o "
                        + "tipo timestamp. Escreva a data junto com a hora, como '2026-11-13 22:30'."),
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
