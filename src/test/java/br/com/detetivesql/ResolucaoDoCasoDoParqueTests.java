package br.com.detetivesql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import br.com.detetivesql.consulta.ExecutorDeConsultas;
import br.com.detetivesql.consulta.ResultadoDaConsulta;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

/**
 * Resolve o caso 2, "Cadê o Pipoca?", usando só SQL, do jeito que o jogador
 * joga: pelo ExecutorDeConsultas, com o usuário somente leitura e o schema
 * parque no search_path. Assim o teste também confere que o jogador lê as
 * tabelas do parque.
 *
 * <p>As consultas e as armadilhas são as de
 * docs/planejamento/05-caso-2-cade-o-pipoca.md. Cada fase precisa levar a uma
 * única resposta, e cada armadilha, à resposta errada que o documento diz.
 */
class ResolucaoDoCasoDoParqueTests extends TesteComBancoDeDados {

    private static final List<String> TABELAS =
            List.of("posts", "pessoas", "escala", "catraca_norte", "catraca_sul", "votos", "gatos");
    private static final String ANTES_DO_SUMICO = "data_hora < '2026-11-22 15:20'";
    private static final String HORA_DA_CESTA = "c.data_hora BETWEEN '2026-11-22 15:25' AND '2026-11-22 15:35'";
    private static final String SUSPEITOS =
            "p.nome IN ('Carla Dutra', 'Henrique Sá', 'Osvaldo Brito', 'Regina Albuquerque')";
    /** As duas catracas numa tabela só, com o UNION ALL. */
    private static final String AS_DUAS_CATRACAS = """
            (SELECT pessoa_id, data_hora, sentido FROM catraca_norte
             UNION ALL
             SELECT pessoa_id, data_hora, sentido FROM catraca_sul) c""";

    @Autowired
    ExecutorDeConsultas executor;

    // ------------------------------------------------------------- fase 1

    @Test
    void fase1_aUltimaFotoDoPipocaEhDaCintia() {
        assertThat(ultimoPost("texto ILIKE '%#pipocaogato%' AND " + ANTES_DO_SUMICO)).isEqualTo("Cíntia Moraes");
        assertThat(ultimoPost("lower(texto) LIKE '%#pipocaogato%' "
                + "AND data_hora BETWEEN '2026-11-22 15:00' AND '2026-11-22 15:20'")).isEqualTo("Cíntia Moraes");
        // Na foto, o Pipoca dorme na caixa e o Urso Bolota está do lado
        assertThat(lista("SELECT texto FROM posts WHERE autor = 'Cíntia Moraes' AND data_hora = '2026-11-22 15:12:30'"))
                .singleElement().asString().contains("#pipocaogato", "Urso Bolota");
    }

    @Test
    void fase1_armadilhas() {
        // O LIKE liga para maiúsculas: acha o post da Bruna, às 15h06
        assertThat(ultimoPost("texto LIKE '%#PipocaOGato%' AND " + ANTES_DO_SUMICO)).isEqualTo("Bruna Teles");
        // Só "pipoca" acha a pipoca de comer, do Rodrigo, às 15h15
        assertThat(ultimoPost("texto ILIKE '%pipoca%' AND " + ANTES_DO_SUMICO)).isEqualTo("Rodrigo Saraiva");
        // Sem o limite de horário, o último post é de depois do sumiço
        assertThat(lista("SELECT data_hora FROM posts WHERE texto ILIKE '%#pipocaogato%' ORDER BY data_hora DESC LIMIT 1"))
                .singleElement().asString().isGreaterThan("2026-11-22 15:20");
        // Sem a hashtag, o último post antes das 15h20 é de outra pessoa
        assertThat(ultimoPost(ANTES_DO_SUMICO)).isNotEqualTo("Cíntia Moraes");
    }

    // ------------------------------------------------------------- fase 2

    @Test
    void fase2_oJucaEstavaNaFantasiaNaHoraDaFoto() {
        assertThat(lista("""
                SELECT p.nome
                FROM escala e
                JOIN pessoas p ON p.id = e.pessoa_id
                WHERE e.posto = 'Urso Bolota'
                  AND '2026-11-22 15:12:30' BETWEEN e.inicio AND e.fim
                """)).containsExactly("Juca Pereira");
    }

    @Test
    void fase2_armadilhas() {
        // Só pela hora, sem a data: entra o Tiago, que fez esse turno no sábado
        assertThat(lista("""
                SELECT p.nome
                FROM escala e
                JOIN pessoas p ON p.id = e.pessoa_id
                WHERE e.posto = 'Urso Bolota'
                  AND '15:12:30' BETWEEN e.inicio::time AND e.fim::time
                ORDER BY p.nome
                """)).containsExactly("Juca Pereira", "Tiago Moura");
        // Juntando pelo id errado, não sobra ninguém da fantasia
        assertThat(lista("""
                SELECT p.nome FROM escala e JOIN pessoas p ON p.id = e.id
                WHERE e.posto = 'Urso Bolota' AND '2026-11-22 15:12:30' BETWEEN e.inicio AND e.fim
                """)).doesNotContain("Juca Pereira");
        // Na hora da foto, a Tenda dos Gatos estava sem ninguém da escala
        assertThat(lista("SELECT posto FROM escala WHERE posto = 'Tenda dos Gatos' "
                + "AND '2026-11-22 15:12:30' BETWEEN inicio AND fim")).isEmpty();
    }

    // ------------------------------------------------------------- fase 3

    @Test
    void fase3_quatroPessoasSairamNaHoraDaCesta() {
        assertThat(quemPassou("c.sentido = 'saída' AND " + HORA_DA_CESTA))
                .containsExactly("Carla Dutra", "Henrique Sá", "Osvaldo Brito", "Regina Albuquerque");
        // Filtrar cada catraca e juntar os nomes com UNION também resolve
        assertThat(lista("""
                SELECT p.nome FROM catraca_norte c JOIN pessoas p ON p.id = c.pessoa_id
                WHERE c.sentido = 'saída' AND %1$s
                UNION
                SELECT p.nome FROM catraca_sul c JOIN pessoas p ON p.id = c.pessoa_id
                WHERE c.sentido = 'saída' AND %1$s
                ORDER BY nome
                """.formatted(HORA_DA_CESTA)))
                .containsExactly("Carla Dutra", "Henrique Sá", "Osvaldo Brito", "Regina Albuquerque");
    }

    @Test
    void fase3_armadilhas() {
        // Uma catraca só: metade dos suspeitos
        assertThat(saidasPor("catraca_norte")).containsExactly("Osvaldo Brito", "Regina Albuquerque");
        assertThat(saidasPor("catraca_sul")).containsExactly("Carla Dutra", "Henrique Sá");
        // Sem o sentido: a Patrícia e o Hugo estavam entrando
        assertThat(quemPassou(HORA_DA_CESTA)).containsExactly("Carla Dutra", "Henrique Sá", "Hugo Dantas",
                "Osvaldo Brito", "Patrícia Gomes", "Regina Albuquerque");
        // Sem a data: duas saídas do sábado no mesmo horário
        assertThat(quemPassou("c.sentido = 'saída' AND c.data_hora::time BETWEEN '15:25' AND '15:35'"))
                .containsExactly("Carla Dutra", "Henrique Sá", "Osvaldo Brito", "Regina Albuquerque",
                        "Teodoro Bento", "Valéria Jardim");
        // Uma janela mais larga pega quem saiu um pouco antes e um pouco depois
        assertThat(quemPassou("c.sentido = 'saída' AND c.data_hora BETWEEN '2026-11-22 15:20' AND '2026-11-22 15:40'"))
                .containsExactly("Carla Dutra", "Henrique Sá", "Juliano Rocha", "Osvaldo Brito",
                        "Regina Albuquerque", "Silvana Prates");
    }

    // ------------------------------------------------------------- fase 4

    @Test
    void fase4_aReginaVotouDeSeisAparelhos() {
        assertThat(aparelhosPorPessoa(SUSPEITOS)).containsExactly(entry("Regina Albuquerque", 6),
                entry("Carla Dutra", 1), entry("Henrique Sá", 1), entry("Osvaldo Brito", 1));
        assertThat(lista("""
                SELECT p.nome
                FROM votos v
                JOIN pessoas p ON p.id = v.pessoa_id
                WHERE %s
                GROUP BY p.nome
                HAVING COUNT(DISTINCT v.aparelho) > 1
                """.formatted(SUSPEITOS))).containsExactly("Regina Albuquerque");
        // Todos os votos dela foram na Duquesa, a gata dela
        assertThat(lista("""
                SELECT DISTINCT g.nome FROM votos v
                JOIN pessoas p ON p.id = v.pessoa_id
                JOIN gatos g ON g.id = v.gato_id
                WHERE p.nome = 'Regina Albuquerque'
                """)).containsExactly("Duquesa");
        assertThat(lista("SELECT p.nome FROM gatos g JOIN pessoas p ON p.id = g.dono_id WHERE g.nome = 'Duquesa'"))
                .containsExactly("Regina Albuquerque");
    }

    @Test
    void fase4_armadilhas() {
        // Contar votos em vez de aparelhos: o Osvaldo votou mais, mas sempre do mesmo celular
        assertThat(lista("SELECT p.nome FROM votos v JOIN pessoas p ON p.id = v.pessoa_id WHERE " + SUSPEITOS
                + " GROUP BY p.nome ORDER BY COUNT(*) DESC LIMIT 1")).containsExactly("Osvaldo Brito");
        // Sem ficar só com os suspeitos: a Bruna, do fã-clube, usou mais aparelhos...
        assertThat(lista("SELECT p.nome FROM votos v JOIN pessoas p ON p.id = v.pessoa_id "
                + "GROUP BY p.nome ORDER BY COUNT(DISTINCT v.aparelho) DESC LIMIT 1")).containsExactly("Bruna Teles");
        // ...mas ela não saiu do parque no domingo
        assertThat(quemPassou("p.nome = 'Bruna Teles' AND c.sentido = 'saída' AND c.data_hora::date = '2026-11-22'"))
                .isEmpty();
    }

    @Test
    void consultaUnicaResolveOCaso() {
        assertThat(lista("""
                WITH saiu_com_a_cesta AS (
                    SELECT pessoa_id FROM catraca_norte
                    WHERE sentido = 'saída' AND data_hora BETWEEN '2026-11-22 15:25' AND '2026-11-22 15:35'
                    UNION
                    SELECT pessoa_id FROM catraca_sul
                    WHERE sentido = 'saída' AND data_hora BETWEEN '2026-11-22 15:25' AND '2026-11-22 15:35'
                )
                SELECT p.nome
                FROM votos v
                JOIN pessoas p ON p.id = v.pessoa_id
                WHERE v.pessoa_id IN (SELECT pessoa_id FROM saiu_com_a_cesta)
                GROUP BY p.nome
                HAVING COUNT(DISTINCT v.aparelho) > 1
                """)).containsExactly("Regina Albuquerque");
    }

    // --------------------------------- regras dos dados (veja o gerador)

    @Test
    void regrasDosDadosDeDistracao() {
        // 1. Perto do sumiço, só os posts da história falam de pipoca
        assertThat(lista("SELECT autor FROM posts WHERE texto ILIKE '%pipoca%' "
                + "AND data_hora BETWEEN '2026-11-22 14:45' AND '2026-11-22 15:20' ORDER BY data_hora"))
                .containsExactly("Ivone Bastos", "Bruna Teles", "Sabrina Holanda", "Cíntia Moraes", "Rodrigo Saraiva");
        // 2. Das 14h30 às 15h45 de domingo, o urso só aparece na foto da Cíntia
        assertThat(lista("SELECT autor FROM posts WHERE texto ILIKE '%urso bolota%' "
                + "AND data_hora BETWEEN '2026-11-22 14:30' AND '2026-11-22 15:45'")).containsExactly("Cíntia Moraes");
        // 3. Perto da hora da cesta, só as passagens da história
        assertThat(contar("SELECT count(*) FROM " + AS_DUAS_CATRACAS
                + " WHERE c.data_hora BETWEEN '2026-11-22 15:15' AND '2026-11-22 15:45'")).isEqualTo(8);
        // 4. Ninguém passou nos minutos das pontas: 15h25 e 15h35 (com ou sem o "=", dá no mesmo)
        assertThat(contar("SELECT count(*) FROM " + AS_DUAS_CATRACAS + " WHERE date_trunc('minute', c.data_hora) "
                + "IN ('2026-11-22 15:25', '2026-11-22 15:35')")).isZero();
        // 5. Cada aparelho é de uma pessoa só
        assertThat(contar("SELECT count(*) FROM (SELECT aparelho FROM votos GROUP BY aparelho "
                + "HAVING COUNT(DISTINCT pessoa_id) > 1) repetidos")).isZero();
    }

    @Test
    void regrasDeCoerencia() {
        // 1. Em cada dia, cada pessoa primeiro entra, e entradas e saídas se alternam
        assertThat(contar("""
                SELECT count(*) FROM (
                    SELECT c.sentido, LAG(c.sentido) OVER (PARTITION BY c.pessoa_id, c.data_hora::date
                                                          ORDER BY c.data_hora) AS anterior
                    FROM %s
                ) passagens
                WHERE (anterior IS NULL AND sentido <> 'entrada') OR anterior = sentido
                """.formatted(AS_DUAS_CATRACAS))).isZero();
        // 2. Todo autor de post está na tabela pessoas e estava dentro do parque na hora do post
        assertThat(contar("SELECT count(*) FROM posts WHERE autor NOT IN (SELECT nome FROM pessoas)")).isZero();
        assertThat(contar("""
                SELECT count(*) FROM posts po JOIN pessoas p ON p.nome = po.autor
                WHERE COALESCE((SELECT c.sentido FROM %s
                                WHERE c.pessoa_id = p.id AND c.data_hora <= po.data_hora
                                  AND c.data_hora::date = po.data_hora::date
                                ORDER BY c.data_hora DESC LIMIT 1), 'fora') <> 'entrada'
                """.formatted(AS_DUAS_CATRACAS))).isZero();
        // 3. Os funcionários estavam no parque durante o turno inteiro
        assertThat(contar("""
                SELECT count(*) FROM escala e
                WHERE EXISTS (SELECT 1 FROM %1$s WHERE c.pessoa_id = e.pessoa_id AND c.data_hora BETWEEN e.inicio AND e.fim)
                   OR COALESCE((SELECT c.sentido FROM %1$s
                                WHERE c.pessoa_id = e.pessoa_id AND c.data_hora <= e.inicio
                                  AND c.data_hora::date = e.inicio::date
                                ORDER BY c.data_hora DESC LIMIT 1), 'fora') <> 'entrada'
                """.formatted(AS_DUAS_CATRACAS))).isZero();
    }

    // --------------------------------------------------------- ajudantes

    /** Roda o SQL como o jogador, no schema do caso 2, e devolve a primeira coluna como texto. */
    private List<String> lista(String sql) {
        ResultadoDaConsulta resultado = executor.executar(sql, "parque", TABELAS);
        assertThat(resultado.cortado()).isFalse();
        return resultado.linhas().stream().map(linha -> String.valueOf(linha.getFirst())).toList();
    }

    private int contar(String sql) {
        return Integer.parseInt(lista(sql).getFirst());
    }

    private String ultimoPost(String filtro) {
        return lista("SELECT autor FROM posts WHERE " + filtro + " ORDER BY data_hora DESC LIMIT 1").getFirst();
    }

    private List<String> quemPassou(String filtro) {
        return lista("SELECT DISTINCT p.nome FROM " + AS_DUAS_CATRACAS
                + " JOIN pessoas p ON p.id = c.pessoa_id WHERE " + filtro + " ORDER BY p.nome");
    }

    private List<String> saidasPor(String catraca) {
        return lista("SELECT p.nome FROM " + catraca + " c JOIN pessoas p ON p.id = c.pessoa_id "
                + "WHERE c.sentido = 'saída' AND " + HORA_DA_CESTA + " ORDER BY p.nome");
    }

    private Map<String, Integer> aparelhosPorPessoa(String filtro) {
        Map<String, Integer> aparelhos = new LinkedHashMap<>();
        ResultadoDaConsulta resultado = executor.executar("""
                SELECT p.nome, COUNT(DISTINCT v.aparelho) AS aparelhos
                FROM votos v
                JOIN pessoas p ON p.id = v.pessoa_id
                WHERE %s
                GROUP BY p.nome
                ORDER BY aparelhos DESC, p.nome
                """.formatted(filtro), "parque", TABELAS);
        resultado.linhas().forEach(linha -> aparelhos.put((String) linha.get(0), ((Number) linha.get(1)).intValue()));
        return aparelhos;
    }
}
