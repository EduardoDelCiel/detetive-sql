package br.com.detetivesql;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import br.com.detetivesql.consulta.ExecutorDeConsultas;
import br.com.detetivesql.consulta.ResultadoDaConsulta;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

/**
 * Resolve o caso 3, "O Fantasma do Museu", usando só SQL, do jeito que o
 * jogador joga: pelo ExecutorDeConsultas, com o usuário somente leitura e o
 * schema museu no search_path. Assim o teste também confere que o jogador lê
 * as tabelas do museu.
 *
 * <p>As consultas e as armadilhas são as de
 * docs/planejamento/06-caso-3-o-fantasma-do-museu.md. Cada fase precisa levar a
 * uma única resposta, e cada armadilha, à resposta errada que o documento diz.
 */
class ResolucaoDoCasoDoMuseuTests extends TesteComBancoDeDados {

    private static final List<String> TABELAS =
            List.of("amostras", "lanternas", "pessoas", "sensores", "rondas", "vendas", "copistas");
    private static final String DAMA_HOJE = "obra = 'A Dama de Azul' AND data = '2026-11-29'";
    private static final String DAMA_2019 = "obra = 'A Dama de Azul' AND data < '2026-01-01'";
    /** Cada movimento com a ronda da mesma sala, no mesmo horário. Sem par, as colunas de r vêm NULL. */
    private static final String MOVIMENTOS_E_RONDAS = """
            sensores s
            LEFT JOIN rondas r ON r.sala = s.sala
                              AND s.data_hora BETWEEN r.inicio AND r.fim""";
    private static final String NAO_DEVOLVEU_NO_SABADO = """
            SELECT p.nome FROM lanternas l JOIN pessoas p ON p.id = l.pessoa_id
            WHERE l.devolucao IS NULL AND l.retirada >= '2026-11-28'""";
    private static final String COMPROU_FTALOCIANINA = """
            SELECT p.nome FROM vendas v JOIN pessoas p ON p.id = v.pessoa_id
            WHERE v.produto LIKE '%ftalocianina%'""";
    private static final String COPISTA_DA_DAMA = """
            SELECT p.nome FROM copistas c JOIN pessoas p ON p.id = c.pessoa_id
            WHERE c.obra = 'A Dama de Azul'""";

    @Autowired
    ExecutorDeConsultas executor;

    // ------------------------------------------------------------- fase 1

    @Test
    void fase1_oAzulDaCopiaEhFtalocianina() {
        assertThat(pigmentos(DAMA_HOJE, DAMA_2019)).containsExactly("azul ftalocianina");
        // Filtrar a obra só em cima também resolve: o azul novo não está em quadro nenhum de 2019
        assertThat(pigmentos(DAMA_HOJE, "data < '2026-01-01'")).containsExactly("azul ftalocianina");
        // O azul novo está no vestido e na fita; o resto da Dama é igual ao de 2019
        assertThat(lista("""
                SELECT a.parte FROM amostras a
                JOIN amostras b ON b.obra = a.obra AND b.parte = a.parte
                WHERE a.obra = 'A Dama de Azul' AND a.data < '2026-01-01' AND b.data = '2026-11-29'
                  AND a.pigmento <> b.pigmento
                ORDER BY a.parte
                """))
                .containsExactly("fita do cabelo", "vestido (corpete)", "vestido (manga)", "vestido (saia)");
    }

    @Test
    void fase1_armadilhas() {
        // Na ordem trocada, sobra o azul de 2019, que sumiu do quadro de hoje
        assertThat(pigmentos(DAMA_2019, DAMA_HOJE)).containsExactly("azul-da-prússia");
        // Sem a obra, entram as tintas da Vista do Porto, que não foi analisada em 2019
        assertThat(pigmentos("data = '2026-11-29'", "data < '2026-01-01'")).containsExactly("amarelo de cádmio",
                "azul cerúleo", "azul ftalocianina", "azul ultramar", "branco de zinco", "verde viridiana");
        // Com a obra só embaixo, entra também o terra de sombra do Barão
        assertThat(pigmentos("data = '2026-11-29'", DAMA_2019)).hasSize(7).contains("terra de sombra");
        // Com UNION em vez de EXCEPT, vêm as tintas dos dois anos juntas
        assertThat(lista("SELECT pigmento FROM amostras WHERE " + DAMA_HOJE
                + " UNION SELECT pigmento FROM amostras WHERE " + DAMA_2019)).hasSize(9);
    }

    // ------------------------------------------------------------- fase 2

    @Test
    void fase2_tresLanternasNaoVoltaramNoSabado() {
        assertThat(lista(NAO_DEVOLVEU_NO_SABADO + " ORDER BY p.nome"))
                .containsExactly("Iolanda Sarmento", "Lúcio Vilela", "Norma Valim");
        // A da Iolanda é a 25, a do Lúcio é a 37 e a da Norma é a 12
        assertThat(lista("""
                SELECT p.nome || ' ' || l.lanterna FROM lanternas l JOIN pessoas p ON p.id = l.pessoa_id
                WHERE l.devolucao IS NULL AND l.retirada::date = '2026-11-28' ORDER BY l.lanterna
                """)).containsExactly("Norma Valim 12", "Iolanda Sarmento 25", "Lúcio Vilela 37");
    }

    @Test
    void fase2_armadilhas() {
        // O "= NULL" nunca dá certo
        assertThat(contar("SELECT count(*) FROM lanternas WHERE devolucao = NULL")).isZero();
        // Sem a data, entram as lanternas que sumiram nos sábados anteriores
        assertThat(lista("SELECT p.nome FROM lanternas l JOIN pessoas p ON p.id = l.pessoa_id "
                + "WHERE l.devolucao IS NULL ORDER BY p.nome")).containsExactly("Edmundo Saldanha",
                "Iolanda Sarmento", "Lúcio Vilela", "Norma Valim", "Rômulo Bastião", "Vânia Calado");
        // BETWEEN com a mesma data nas duas pontas só pega a meia-noite
        assertThat(contar("SELECT count(*) FROM lanternas WHERE devolucao IS NULL "
                + "AND retirada BETWEEN '2026-11-28' AND '2026-11-28'")).isZero();
        // O Gaspar, que também copia a Dama, devolveu a dele às 21h52
        assertThat(lista("""
                SELECT l.devolucao FROM lanternas l JOIN pessoas p ON p.id = l.pessoa_id
                WHERE p.nome = 'Gaspar Moreno' AND l.retirada >= '2026-11-28'
                """)).containsExactly("2026-11-28 21:52:18");
    }

    // ------------------------------------------------------------- fase 3

    @Test
    void fase3_oFantasmaSeMexeuPrimeiroNoAtelie() {
        List<String> semRonda = movimentosSemRonda("s.data_hora >= '2026-11-29'");
        assertThat(semRonda).hasSize(25)
                .startsWith("Ateliê 2026-11-29 01:41:12", "Ateliê 2026-11-29 01:42:05", "Ateliê 2026-11-29 01:43:31",
                        "Corredor 2026-11-29 01:44:09", "Sala Azul 2026-11-29 01:44:41")
                // Os dois últimos são do vigia, correndo para a guarita
                .contains("Escadaria 2026-11-29 02:13:31", "Hall 2026-11-29 02:13:57")
                // E o fantasma terminou a noite parado no Ateliê
                .endsWith("Ateliê 2026-11-29 02:39:55");
        // Dá no mesmo com o NOT EXISTS
        assertThat(lista("""
                SELECT s.sala FROM sensores s
                WHERE s.data_hora >= '2026-11-29'
                  AND NOT EXISTS (SELECT 1 FROM rondas r
                                  WHERE r.sala = s.sala AND s.data_hora BETWEEN r.inicio AND r.fim)
                ORDER BY s.data_hora LIMIT 1
                """)).containsExactly("Ateliê");
    }

    @Test
    void fase3_armadilhas() {
        // Sem a data, o primeiro é o morcego da Capela, na quinta para sexta
        assertThat(movimentosSemRonda("TRUE").getFirst()).isEqualTo("Capela 2026-11-27 03:41:20");
        // Desde o sábado, o primeiro é a cortina da Biblioteca, na sexta para sábado
        assertThat(movimentosSemRonda("s.data_hora >= '2026-11-28'").getFirst())
                .isEqualTo("Biblioteca 2026-11-28 04:12:05");
        // Sem o LEFT JOIN, o primeiro movimento de domingo é do vigia, na ronda da meia-noite
        assertThat(lista("SELECT s.sala FROM sensores s JOIN rondas r ON r.sala = s.sala "
                + "AND s.data_hora BETWEEN r.inicio AND r.fim WHERE s.data_hora >= '2026-11-29' "
                + "ORDER BY s.data_hora LIMIT 1")).containsExactly("Hall");
        assertThat(lista("SELECT sala FROM sensores WHERE data_hora >= '2026-11-29' ORDER BY data_hora LIMIT 1"))
                .containsExactly("Hall");
        // Juntando só pela sala, todo movimento acha alguma ronda e não sobra nada
        assertThat(contar("SELECT count(*) FROM sensores s LEFT JOIN rondas r ON r.sala = s.sala "
                + "WHERE r.id IS NULL AND s.data_hora >= '2026-11-29'")).isZero();
        // A sala com mais movimentos sem ronda é a Sala Azul, onde ele trocou os quadros, e não onde se escondeu
        assertThat(lista("SELECT s.sala FROM " + MOVIMENTOS_E_RONDAS
                + " WHERE r.id IS NULL AND s.data_hora >= '2026-11-29' GROUP BY s.sala ORDER BY count(*) DESC LIMIT 1"))
                .containsExactly("Sala Azul");
    }

    // ------------------------------------------------------------- fase 4

    @Test
    void fase4_soOLucioEstaNasTresListas() {
        assertThat(lista(NAO_DEVOLVEU_NO_SABADO + " INTERSECT " + COMPROU_FTALOCIANINA + " INTERSECT " + COPISTA_DA_DAMA))
                .containsExactly("Lúcio Vilela");
        // A ordem das listas não muda a resposta
        assertThat(lista(COPISTA_DA_DAMA + " INTERSECT " + COMPROU_FTALOCIANINA + " INTERSECT " + NAO_DEVOLVEU_NO_SABADO))
                .containsExactly("Lúcio Vilela");
        // Pelo pessoa_id também dá uma pessoa só
        assertThat(lista("""
                SELECT pessoa_id FROM lanternas WHERE devolucao IS NULL AND retirada >= '2026-11-28'
                INTERSECT
                SELECT pessoa_id FROM vendas WHERE produto LIKE '%ftalocianina%'
                INTERSECT
                SELECT pessoa_id FROM copistas WHERE obra = 'A Dama de Azul'
                """)).hasSize(1);
        assertThat(lista("SELECT papel FROM pessoas WHERE nome = 'Lúcio Vilela'")).containsExactly("copista");
    }

    @Test
    void fase4_armadilhas() {
        // Duas listas só: sobram duas pessoas, com o Lúcio em todas
        assertThat(lista(NAO_DEVOLVEU_NO_SABADO + " INTERSECT " + COMPROU_FTALOCIANINA + " ORDER BY nome"))
                .containsExactly("Lúcio Vilela", "Norma Valim");
        assertThat(lista(NAO_DEVOLVEU_NO_SABADO + " INTERSECT " + COPISTA_DA_DAMA + " ORDER BY nome"))
                .containsExactly("Iolanda Sarmento", "Lúcio Vilela");
        assertThat(lista(COMPROU_FTALOCIANINA + " INTERSECT " + COPISTA_DA_DAMA + " ORDER BY nome"))
                .containsExactly("Gaspar Moreno", "Lúcio Vilela");
        // Qualquer azul serve para a Iolanda, que comprou azul-da-prússia
        assertThat(lista(NAO_DEVOLVEU_NO_SABADO + " INTERSECT "
                + COMPROU_FTALOCIANINA.replace("%ftalocianina%", "%azul%") + " INTERSECT " + COPISTA_DA_DAMA
                + " ORDER BY nome")).containsExactly("Iolanda Sarmento", "Lúcio Vilela");
        // Com UNION em vez de INTERSECT, vem todo mundo das três listas
        assertThat(lista(NAO_DEVOLVEU_NO_SABADO + " UNION " + COMPROU_FTALOCIANINA + " UNION " + COPISTA_DA_DAMA))
                .hasSize(8);
        // Sem a data e sem a obra, a resposta continua a mesma: a Norma não é copista
        assertThat(lista("""
                SELECT p.nome FROM lanternas l JOIN pessoas p ON p.id = l.pessoa_id WHERE l.devolucao IS NULL
                INTERSECT %s
                INTERSECT SELECT p.nome FROM copistas c JOIN pessoas p ON p.id = c.pessoa_id
                """.formatted(COMPROU_FTALOCIANINA))).containsExactly("Lúcio Vilela");
    }

    @Test
    void consultaUnicaResolveOCaso() {
        // O pigmento da fase 1 vira o filtro das vendas da fase 4
        assertThat(lista("""
                WITH pigmento_da_copia AS (
                    SELECT pigmento FROM amostras WHERE %s
                    EXCEPT
                    SELECT pigmento FROM amostras WHERE %s
                )
                SELECT p.nome FROM lanternas l JOIN pessoas p ON p.id = l.pessoa_id
                WHERE l.devolucao IS NULL AND l.retirada >= '2026-11-28'
                INTERSECT
                SELECT p.nome FROM vendas v JOIN pessoas p ON p.id = v.pessoa_id
                WHERE v.produto LIKE '%%' || (SELECT pigmento FROM pigmento_da_copia) || '%%'
                INTERSECT
                SELECT p.nome FROM copistas c JOIN pessoas p ON p.id = c.pessoa_id
                WHERE c.obra = 'A Dama de Azul'
                """.formatted(DAMA_HOJE, DAMA_2019))).containsExactly("Lúcio Vilela");
    }

    // --------------------------------- regras dos dados (veja o gerador)

    @Test
    void regrasDosDadosDeDistracao() {
        // 1. Sem ronda, só o fantasma, o vigia fugindo, o morcego da Capela e a cortina da Biblioteca
        assertThat(movimentosSemRonda("TRUE")).hasSize(30);
        assertThat(movimentosSemRonda("s.data_hora < '2026-11-29'")).containsExactly(
                "Capela 2026-11-27 03:41:20", "Capela 2026-11-27 03:41:52", "Capela 2026-11-27 03:42:31",
                "Biblioteca 2026-11-28 04:12:05", "Biblioteca 2026-11-28 04:12:44");
        // 2. Os sensores só ficam ligados das 22h30 às 6h58
        assertThat(contar("SELECT count(*) FROM sensores "
                + "WHERE data_hora::time > '06:58' AND data_hora::time < '22:30'")).isZero();
        // 3. Seis lanternas não voltaram, e nenhuma delas foi emprestada de novo
        assertThat(contar("SELECT count(*) FROM lanternas WHERE devolucao IS NULL")).isEqualTo(6);
        assertThat(contar("""
                SELECT count(*) FROM lanternas perdida
                JOIN lanternas depois ON depois.lanterna = perdida.lanterna AND depois.retirada > perdida.retirada
                WHERE perdida.devolucao IS NULL
                """)).isZero();
        // 4. Só seis pessoas compraram azul ftalocianina, e só o Lúcio comprou a tela do tamanho da Dama
        assertThat(lista("SELECT DISTINCT nome FROM (" + COMPROU_FTALOCIANINA + ") compradores ORDER BY nome"))
                .containsExactly("Gaspar Moreno", "Lúcio Vilela", "Norma Valim", "Plínio Werneck",
                        "Selma Dorneles", "Túlio Gusmão");
        assertThat(lista("SELECT p.nome FROM vendas v JOIN pessoas p ON p.id = v.pessoa_id "
                + "WHERE v.produto LIKE '%73 x 92%'")).containsExactly("Lúcio Vilela");
        // 5. O Retrato do Barão de hoje é igual ao de 2019
        assertThat(contar("""
                SELECT count(*) FROM (
                    (SELECT parte, pigmento FROM amostras WHERE obra = 'Retrato do Barão' AND data = '2026-11-29'
                     EXCEPT
                     SELECT parte, pigmento FROM amostras WHERE obra = 'Retrato do Barão' AND data < '2026-01-01')
                    UNION ALL
                    (SELECT parte, pigmento FROM amostras WHERE obra = 'Retrato do Barão' AND data < '2026-01-01'
                     EXCEPT
                     SELECT parte, pigmento FROM amostras WHERE obra = 'Retrato do Barão' AND data = '2026-11-29')
                ) diferencas
                """)).isZero();
    }

    @Test
    void regrasDeCoerencia() {
        // 1. Cada lanterna sai uma vez por noite, cada pessoa pega uma só, e só nos sábados
        assertThat(contar("SELECT count(*) FROM (SELECT lanterna FROM lanternas "
                + "GROUP BY lanterna, retirada::date HAVING count(*) > 1) repetidas")).isZero();
        assertThat(contar("SELECT count(*) FROM (SELECT pessoa_id FROM lanternas "
                + "GROUP BY pessoa_id, retirada::date HAVING count(*) > 1) repetidas")).isZero();
        assertThat(contar("SELECT count(*) FROM lanternas WHERE EXTRACT(DOW FROM retirada) <> 6")).isZero();
        // 2. A Casa das Tintas não abre no domingo
        assertThat(contar("SELECT count(*) FROM vendas WHERE EXTRACT(DOW FROM data_hora) = 0")).isZero();
        // 3. O vigia confere uma sala de cada vez
        assertThat(contar("SELECT count(*) FROM rondas a JOIN rondas b "
                + "ON a.id < b.id AND a.inicio < b.fim AND b.inicio < a.fim")).isZero();
        // 4. Depois do susto, o seu Ademar ficou na guarita até a ronda das 6h
        assertThat(contar("SELECT count(*) FROM rondas "
                + "WHERE inicio > '2026-11-29 02:13:15' AND inicio < '2026-11-29 06:00'")).isZero();
        assertThat(lista("SELECT DISTINCT p.nome FROM rondas r JOIN pessoas p ON p.id = r.pessoa_id "
                + "WHERE r.inicio >= '2026-11-28 12:00'")).containsExactly("Ademar Souto");
        // 5. Em 28/11, três pessoas podiam copiar a Dama de Azul
        assertThat(lista(COPISTA_DA_DAMA + " AND '2026-11-28' BETWEEN c.inicio AND c.fim ORDER BY p.nome"))
                .containsExactly("Gaspar Moreno", "Iolanda Sarmento", "Lúcio Vilela");
    }

    // --------------------------------------------------------- ajudantes

    /** Roda o SQL como o jogador, no schema do caso 3, e devolve a primeira coluna como texto. */
    private List<String> lista(String sql) {
        ResultadoDaConsulta resultado = executor.executar(sql, "museu", TABELAS);
        assertThat(resultado.cortado()).isFalse();
        return resultado.linhas().stream().map(linha -> String.valueOf(linha.getFirst())).toList();
    }

    private int contar(String sql) {
        return Integer.parseInt(lista(sql).getFirst());
    }

    /** Os pigmentos das amostras do primeiro filtro que não aparecem nas do segundo, em ordem. */
    private List<String> pigmentos(String filtroDeCima, String filtroDeBaixo) {
        return lista("SELECT pigmento FROM amostras WHERE " + filtroDeCima
                + " EXCEPT SELECT pigmento FROM amostras WHERE " + filtroDeBaixo + " ORDER BY pigmento");
    }

    /** Os movimentos sem ronda que passam no filtro, em ordem, como "sala data_hora". */
    private List<String> movimentosSemRonda(String filtro) {
        return lista("SELECT s.sala || ' ' || s.data_hora FROM " + MOVIMENTOS_E_RONDAS
                + " WHERE r.id IS NULL AND " + filtro + " ORDER BY s.data_hora");
    }
}
