package br.com.detetivesql;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import br.com.detetivesql.consulta.ExecutorDeConsultas;
import br.com.detetivesql.consulta.ResultadoDaConsulta;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

/**
 * Resolve o caso 5, "Nevasca no Hotel Pico Gelado", usando só SQL, do jeito que
 * o jogador joga: pelo ExecutorDeConsultas, com o usuário somente leitura e o
 * schema hotel no search_path. Assim o teste também confere que o jogador lê
 * as tabelas do hotel.
 *
 * <p>As consultas e as armadilhas são as de
 * docs/planejamento/08-caso-5-nevasca-no-hotel-pico-gelado.md. Cada fase precisa
 * levar a uma única resposta, e cada armadilha, à resposta errada que o
 * documento diz.
 */
class ResolucaoDoCasoDoHotelTests extends TesteComBancoDeDados {

    private static final List<String> TABELAS =
            List.of("pessoas", "passagens", "salas", "temperaturas", "neve", "aparelhos", "conexoes");
    /** A hora em que o Bento saiu pela Porta da Neve. */
    private static final String SAIDA_DO_BENTO = """
            WITH saida_do_bento AS (
                SELECT pa.data_hora AS hora FROM passagens pa JOIN pessoas p ON p.id = pa.pessoa_id
                WHERE p.nome = 'Bento Valadares' AND pa.sentido = 'saída'
            )
            """;
    /** A última leitura de cada sala até as 7h tem a posição 1. */
    private static final String NUMERADAS = """
            WITH numeradas AS (
                SELECT sala, data_hora, graus,
                       ROW_NUMBER() OVER (PARTITION BY sala ORDER BY data_hora %s) AS posicao
                FROM temperaturas WHERE data_hora <= '2026-12-19 07:00'
            )
            SELECT n.sala FROM numeradas n JOIN salas s ON s.nome = n.sala
            WHERE n.posicao = 1 AND n.graus > 15 %s ORDER BY n.sala
            """;
    /** Quanto nevou em cada medida, comparada com a anterior. */
    private static final String MEDIDAS = """
            WITH medidas AS (
                SELECT data_hora, altura_cm - LAG(altura_cm) OVER (ORDER BY data_hora) AS nevou FROM neve
            )
            """;
    /** Cada leitura do Observatório com a temperatura e a hora da anterior. */
    private static final String LEITURAS_DO_OBSERVATORIO = """
            WITH leituras AS (
                SELECT data_hora, graus,
                       LAG(graus) OVER (ORDER BY data_hora) AS graus_antes,
                       LAG(data_hora) OVER (ORDER BY data_hora) AS hora_antes
                FROM temperaturas WHERE sala = 'Observatório'
            ),
            esquentou AS (
                SELECT hora_antes, data_hora FROM leituras WHERE graus > graus_antes ORDER BY data_hora LIMIT 1
            )
            """;
    private static final String DONO_DA_CONEXAO = """
            conexoes c
            JOIN aparelhos a ON a.codigo = c.aparelho
            JOIN pessoas p ON p.id = a.pessoa_id""";

    @Autowired
    ExecutorDeConsultas executor;

    // ------------------------------------------------------------- fase 1

    @Test
    void fase1_tresPessoasSairamAteMeiaHoraDepoisDoBento() {
        assertThat(lista(SAIDA_DO_BENTO + "SELECT hora FROM saida_do_bento")).containsExactly("2026-12-18 23:10:00");
        assertThat(saidasDepoisDoBento("pa.data_hora > s.hora AND pa.data_hora <= s.hora + INTERVAL '30 minutes'"))
                .containsExactly("Caio Valadares", "Dalva Pires", "Otto Brandão");
        // Com a hora escrita à mão, dá no mesmo
        assertThat(lista("SELECT p.nome FROM passagens pa JOIN pessoas p ON p.id = pa.pessoa_id "
                + "WHERE pa.sentido = 'saída' AND pa.data_hora > '2026-12-18 23:10' "
                + "AND pa.data_hora <= '2026-12-18 23:40' ORDER BY p.nome"))
                .containsExactly("Caio Valadares", "Dalva Pires", "Otto Brandão");
        // Os três voltaram antes da meia-noite
        assertThat(lista("SELECT p.nome || ' ' || pa.data_hora FROM passagens pa JOIN pessoas p ON p.id = pa.pessoa_id "
                + "WHERE pa.sentido = 'entrada' AND p.nome IN ('Caio Valadares', 'Dalva Pires', 'Otto Brandão') "
                + "ORDER BY pa.data_hora")).containsExactly("Dalva Pires 2026-12-18 23:26:30",
                "Caio Valadares 2026-12-18 23:31:05", "Otto Brandão 2026-12-18 23:52:40");
    }

    @Test
    void fase1_armadilhas() {
        // Com >=, o próprio Bento entra na lista
        assertThat(saidasDepoisDoBento("pa.data_hora >= s.hora AND pa.data_hora <= s.hora + INTERVAL '30 minutes'"))
                .containsExactly("Bento Valadares", "Caio Valadares", "Dalva Pires", "Otto Brandão");
        // Sem o sentido, entra a Rosa, que só estava voltando para dentro
        assertThat(lista(SAIDA_DO_BENTO + """
                SELECT DISTINCT p.nome FROM passagens pa JOIN pessoas p ON p.id = pa.pessoa_id
                JOIN saida_do_bento s ON pa.data_hora > s.hora AND pa.data_hora <= s.hora + INTERVAL '30 minutes'
                ORDER BY p.nome
                """)).containsExactly("Caio Valadares", "Dalva Pires", "Otto Brandão", "Rosa Amaral");
        // Contando desde as 23h, entra o Hélio, que saiu e voltou antes do Bento
        assertThat(lista("SELECT p.nome FROM passagens pa JOIN pessoas p ON p.id = pa.pessoa_id "
                + "WHERE pa.sentido = 'saída' AND pa.data_hora > '2026-12-18 23:00' "
                + "AND pa.data_hora <= '2026-12-18 23:40' AND p.nome <> 'Bento Valadares' ORDER BY p.nome"))
                .containsExactly("Caio Valadares", "Dalva Pires", "Hélio Barreto", "Otto Brandão");
        // Sem o fim da meia hora, vem a madrugada inteira
        assertThat(saidasDepoisDoBento("pa.data_hora > s.hora")).hasSize(9)
                .contains("Tadeu Moura", "Anselmo Rocha", "Graça Lima", "Zeca Antunes");
    }

    // ------------------------------------------------------------- fase 2

    @Test
    void fase2_oObservatorioEstavaQuenteAs7h() {
        assertThat(lista(NUMERADAS.formatted("DESC", "AND s.situacao = 'fechada no inverno'")))
                .containsExactly("Observatório");
        // A última leitura do Observatório antes das 7h
        assertThat(lista("SELECT data_hora || ' ' || graus FROM temperaturas WHERE sala = 'Observatório' "
                + "AND data_hora <= '2026-12-19 07:00' ORDER BY data_hora DESC LIMIT 1"))
                .containsExactly("2026-12-19 06:40:19 20.7");
        assertThat(lista("SELECT nome FROM salas WHERE situacao = 'fechada no inverno' ORDER BY nome"))
                .containsExactly("Capela", "Observatório", "Solário");
    }

    @Test
    void fase2_armadilhas() {
        // Com a ordem crescente, a posição 1 é a primeira leitura da noite: a Capela, aquecida para as fotos
        assertThat(lista(NUMERADAS.formatted("ASC", "AND s.situacao = 'fechada no inverno'")))
                .containsExactly("Capela");
        // Com o MAX, a Capela das 18h entra junto
        assertThat(lista("""
                SELECT t.sala FROM temperaturas t JOIN salas s ON s.nome = t.sala
                WHERE s.situacao = 'fechada no inverno' AND t.data_hora <= '2026-12-19 07:00'
                GROUP BY t.sala HAVING MAX(t.graus) > 15 ORDER BY t.sala
                """)).containsExactly("Capela", "Observatório");
        // Às 7h em ponto, nenhum termostato mandou leitura
        assertThat(contar("SELECT count(*) FROM temperaturas WHERE data_hora = '2026-12-19 07:00'")).isZero();
        // Sem o filtro das salas fechadas, vêm todas as salas abertas também
        assertThat(lista(NUMERADAS.formatted("DESC", ""))).hasSize(10).contains("Observatório", "Cozinha");
    }

    // ------------------------------------------------------------- fase 3

    @Test
    void fase3_oAnselmoSaiuDepoisQueANeveParou() {
        assertThat(lista(MEDIDAS + "SELECT MAX(data_hora) FROM medidas WHERE nevou > 0"))
                .containsExactly("2026-12-19 02:50:00");
        assertThat(saidasDepoisDaNeve("MAX(data_hora)", "medidas WHERE nevou > 0", true))
                .containsExactly("Anselmo Rocha");
        // Ele voltou às 3h41, de costas, pisando nas próprias pegadas
        assertThat(lista("SELECT pa.sentido || ' ' || pa.data_hora FROM passagens pa JOIN pessoas p ON p.id = pa.pessoa_id "
                + "WHERE p.nome = 'Anselmo Rocha' ORDER BY pa.data_hora")).containsExactly(
                "saída 2026-12-19 00:45:10", "entrada 2026-12-19 01:04:50",
                "saída 2026-12-19 03:12:00", "entrada 2026-12-19 03:41:20");
    }

    @Test
    void fase3_armadilhas() {
        // A primeira medida sem neve é a da pausa, à 1h10: entra a Graça, que foi buscar lenha
        assertThat(lista(MEDIDAS + "SELECT MIN(data_hora) FROM medidas WHERE nevou = 0"))
                .containsExactly("2026-12-19 01:10:00");
        assertThat(saidasDepoisDaNeve("MIN(data_hora)", "medidas WHERE nevou = 0", true))
                .containsExactly("Anselmo Rocha", "Graça Lima");
        // Sem o limite das 7h, entra quem saiu de manhã para ver o estrago
        assertThat(saidasDepoisDaNeve("MAX(data_hora)", "medidas WHERE nevou > 0", false))
                .hasSize(5).contains("Anselmo Rocha", "Zeca Antunes", "Tadeu Moura");
        // A última medida da tabela é a das 8h: depois dela, ninguém saiu
        assertThat(saidasDepoisDaNeve("MAX(data_hora)", "neve", false)).isEmpty();
    }

    // ------------------------------------------------------------- fase 4

    @Test
    void fase4_oBentoLigouOAquecedor() {
        assertThat(lista(LEITURAS_DO_OBSERVATORIO + "SELECT hora_antes || ' ' || data_hora FROM esquentou"))
                .containsExactly("2026-12-18 22:01:19 2026-12-18 23:45:19");
        assertThat(lista(LEITURAS_DO_OBSERVATORIO + "SELECT p.nome || ' ' || c.aparelho || ' ' || c.data_hora FROM "
                + DONO_DA_CONEXAO + " JOIN esquentou e ON c.data_hora > e.hora_antes AND c.data_hora < e.data_hora "
                + "WHERE c.sala = 'Observatório'")).containsExactly("Bento Valadares CEL-7316 2026-12-18 23:41:50");
        // Até o aquecedor, o Observatório só esfriou: 3,4, 2,9 e 2,5 graus
        assertThat(lista("SELECT graus FROM temperaturas WHERE sala = 'Observatório' "
                + "AND data_hora <= '2026-12-18 23:45:19' ORDER BY data_hora"))
                .containsExactly("3.4", "2.9", "2.5", "3.6");
    }

    @Test
    void fase4_armadilhas() {
        // Todo mundo que se conectou no Observatório: o Bento e o Anselmo, que levou a sopa
        assertThat(lista("SELECT DISTINCT p.nome FROM " + DONO_DA_CONEXAO + " WHERE c.sala = 'Observatório' "
                + "ORDER BY p.nome")).containsExactly("Anselmo Rocha", "Bento Valadares");
        // Depois da primeira leitura acima de 15 graus, o primeiro a se conectar é o Anselmo
        assertThat(lista("""
                WITH quente AS (SELECT MIN(data_hora) AS hora FROM temperaturas WHERE sala = 'Observatório' AND graus > 15)
                SELECT p.nome FROM %s JOIN quente q ON c.data_hora > q.hora
                WHERE c.sala = 'Observatório' ORDER BY c.data_hora LIMIT 1
                """.formatted(DONO_DA_CONEXAO))).containsExactly("Anselmo Rocha");
        // Sem a sala nas conexões, vem o hotel inteiro
        assertThat(contar(LEITURAS_DO_OBSERVATORIO + "SELECT count(DISTINCT p.id) FROM " + DONO_DA_CONEXAO
                + " JOIN esquentou e ON c.data_hora > e.hora_antes AND c.data_hora < e.data_hora")).isGreaterThan(20);
        // O celular é a resposta errada: a fase pede o dono
        assertThat(lista("SELECT tipo FROM aparelhos WHERE codigo = 'CEL-7316'")).containsExactly("celular");
    }

    @Test
    void consultaUnicaResolveOCaso() {
        // Em qualquer sala fechada no inverno, quem estava lá quando a temperatura subiu pela primeira vez
        assertThat(lista("""
                WITH leituras AS (
                    SELECT sala, data_hora, graus,
                           LAG(graus) OVER (PARTITION BY sala ORDER BY data_hora) AS graus_antes,
                           LAG(data_hora) OVER (PARTITION BY sala ORDER BY data_hora) AS hora_antes
                    FROM temperaturas
                ),
                subiu AS (
                    SELECT l.sala, l.hora_antes, l.data_hora,
                           ROW_NUMBER() OVER (PARTITION BY l.sala ORDER BY l.data_hora) AS vez
                    FROM leituras l JOIN salas s ON s.nome = l.sala
                    WHERE s.situacao = 'fechada no inverno' AND l.graus > l.graus_antes
                )
                SELECT DISTINCT p.nome FROM subiu
                JOIN conexoes c ON c.sala = subiu.sala AND c.data_hora > subiu.hora_antes AND c.data_hora < subiu.data_hora
                JOIN aparelhos a ON a.codigo = c.aparelho
                JOIN pessoas p ON p.id = a.pessoa_id
                WHERE subiu.vez = 1
                """)).containsExactly("Bento Valadares");
    }

    // --------------------------------- regras dos dados (veja o gerador)

    @Test
    void regrasDosDadosDeDistracao() {
        // 1. O Bento passou uma vez só pela Porta da Neve, e todo o resto voltou
        assertThat(lista("SELECT pa.sentido || ' ' || pa.data_hora FROM passagens pa JOIN pessoas p "
                + "ON p.id = pa.pessoa_id WHERE p.nome = 'Bento Valadares'")).containsExactly("saída 2026-12-18 23:10:00");
        assertThat(lista("""
                SELECT p.nome FROM passagens pa JOIN pessoas p ON p.id = pa.pessoa_id
                GROUP BY p.nome HAVING count(*) FILTER (WHERE pa.sentido = 'saída')
                                    <> count(*) FILTER (WHERE pa.sentido = 'entrada')
                """)).containsExactly("Bento Valadares");
        // 2. Cada um alterna saída e entrada, começando pela saída
        assertThat(contar("""
                WITH ordem AS (
                    SELECT sentido, LAG(sentido) OVER (PARTITION BY pessoa_id ORDER BY data_hora) AS antes
                    FROM passagens
                )
                SELECT count(*) FROM ordem WHERE sentido = antes OR (antes IS NULL AND sentido = 'entrada')
                """)).isZero();
        // 3. A neve: forte até a 1h, pausa da 1h10 à 1h30, fraca até as 2h50 e parada depois, a cada 10 minutos
        assertThat(contar("SELECT count(*) FROM neve")).isEqualTo(85);
        assertThat(lista(MEDIDAS + "SELECT data_hora FROM medidas WHERE nevou = 0 ORDER BY data_hora LIMIT 4"))
                .containsExactly("2026-12-19 01:10:00", "2026-12-19 01:20:00", "2026-12-19 01:30:00",
                        "2026-12-19 03:00:00");
        assertThat(contar(MEDIDAS + "SELECT count(*) FROM medidas WHERE nevou < 0")).isZero();
        // 4. No Observatório, só os celulares do Bento e do Anselmo; o do Anselmo, uma vez só, na hora da sopa
        assertThat(lista("SELECT c.aparelho || ' ' || count(*) FROM conexoes c WHERE c.sala = 'Observatório' "
                + "GROUP BY c.aparelho ORDER BY c.aparelho")).containsExactly("CEL-5094 1", "CEL-7316 7");
        assertThat(lista("SELECT data_hora FROM conexoes WHERE aparelho = 'CEL-5094' AND sala = 'Observatório'"))
                .containsExactly("2026-12-19 00:52:30");
        // 5. Ninguém no Solário, e na Capela só até as 19h30, nas fotos do lançamento
        assertThat(contar("SELECT count(*) FROM conexoes WHERE sala = 'Solário' "
                + "OR (sala = 'Capela' AND data_hora >= '2026-12-18 19:30')")).isZero();
        // 6. O Wi-Fi não chega lá fora: nenhum celular se conecta enquanto o dono está na neve, a não ser no
        //    Observatório
        assertThat(contar("""
                WITH idas AS (
                    SELECT pessoa_id, sentido, data_hora AS saida,
                           LEAD(data_hora) OVER (PARTITION BY pessoa_id ORDER BY data_hora) AS volta
                    FROM passagens
                )
                SELECT count(*) FROM idas i
                JOIN aparelhos a ON a.pessoa_id = i.pessoa_id AND a.tipo = 'celular'
                JOIN conexoes c ON c.aparelho = a.codigo
                WHERE i.sentido = 'saída' AND c.sala <> 'Observatório'
                  AND c.data_hora >= i.saida AND (i.volta IS NULL OR c.data_hora <= i.volta)
                """)).isZero();
    }

    @Test
    void regrasDeCoerencia() {
        // 1. Tudo acontece entre as 18h de sexta e as 8h de sábado
        for (String tabela : List.of("passagens", "temperaturas", "neve", "conexoes")) {
            assertThat(contar("SELECT count(*) FROM " + tabela
                    + " WHERE data_hora NOT BETWEEN '2026-12-18 18:00' AND '2026-12-19 08:00'")).isZero();
        }
        // 2. Cada pessoa tem um celular, e só um
        assertThat(contar("SELECT count(*) FROM pessoas p WHERE (SELECT count(*) FROM aparelhos a "
                + "WHERE a.pessoa_id = p.id AND a.tipo = 'celular') <> 1")).isZero();
        // 3. O notebook e o tablet ficam no quarto: na Ala Sul do dono e dos convidados, na Ala Norte dos hóspedes e
        //    na ala dos funcionários
        assertThat(contar("""
                SELECT count(*) FROM conexoes c
                JOIN aparelhos a ON a.codigo = c.aparelho
                JOIN pessoas p ON p.id = a.pessoa_id
                WHERE a.tipo <> 'celular'
                  AND c.sala <> CASE p.papel WHEN 'hóspede' THEN 'Ala Norte'
                                             WHEN 'funcionário' THEN 'Ala dos Funcionários'
                                             ELSE 'Ala Sul' END
                """)).isZero();
        // 4. O termostato manda a temperatura quando ela muda meio grau, e pelo menos a cada 2 horas
        assertThat(contar("""
                WITH leituras AS (
                    SELECT graus, graus - LAG(graus) OVER (PARTITION BY sala ORDER BY data_hora) AS mudou,
                           data_hora - LAG(data_hora) OVER (PARTITION BY sala ORDER BY data_hora) AS passou
                    FROM temperaturas
                )
                SELECT count(*) FROM leituras
                WHERE passou > INTERVAL '2 hours' OR (abs(mudou) < 0.5 AND passou < INTERVAL '2 hours')
                """)).isZero();
        // 5. Os papéis: um dono, seis convidados, seis funcionários e o resto de hóspedes
        assertThat(lista("SELECT papel || ' ' || count(*) FROM pessoas GROUP BY papel ORDER BY papel"))
                .containsExactly("convidado 6", "dono 1", "funcionário 6", "hóspede 32");
    }

    // --------------------------------------------------------- ajudantes

    /** Roda o SQL como o jogador, no schema do caso 5, e devolve a primeira coluna como texto. */
    private List<String> lista(String sql) {
        ResultadoDaConsulta resultado = executor.executar(sql, "hotel", TABELAS);
        assertThat(resultado.cortado()).isFalse();
        return resultado.linhas().stream().map(linha -> String.valueOf(linha.getFirst())).toList();
    }

    private int contar(String sql) {
        return Integer.parseInt(lista(sql).getFirst());
    }

    /** Quem saiu pela Porta da Neve com a condição de horário, em ordem alfabética. */
    private List<String> saidasDepoisDoBento(String condicao) {
        return lista(SAIDA_DO_BENTO + "SELECT DISTINCT p.nome FROM passagens pa JOIN pessoas p ON p.id = pa.pessoa_id "
                + "JOIN saida_do_bento s ON " + condicao + " WHERE pa.sentido = 'saída' ORDER BY p.nome");
    }

    /** Quem saiu depois da hora calculada (hora, de onde), com ou sem o limite das 7h, em ordem alfabética. */
    private List<String> saidasDepoisDaNeve(String hora, String deOnde, boolean ateAs7h) {
        return lista(MEDIDAS + ", parou AS (SELECT " + hora + " AS hora FROM " + deOnde + ") "
                + "SELECT DISTINCT p.nome FROM passagens pa JOIN pessoas p ON p.id = pa.pessoa_id "
                + "JOIN parou ON pa.data_hora > parou.hora "
                + "WHERE pa.sentido = 'saída'" + (ateAs7h ? " AND pa.data_hora < '2026-12-19 07:00'" : "")
                + " ORDER BY p.nome");
    }
}
