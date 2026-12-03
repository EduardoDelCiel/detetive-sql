package br.com.detetivesql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Resolve o caso inteiro usando só SQL, no banco carregado pelas migrações.
 *
 * <p>As consultas são as de docs/planejamento/02-fases.md e
 * 04-dados-do-caso.md. Cada fase precisa levar a uma única resposta, e cada
 * armadilha descrita lá precisa levar à resposta errada que o documento diz.
 */
class ResolucaoDoCasoTests extends TesteComBancoDeDados {

    private static final String MOCHILA = "c.produto = 'Mochila Bug Zero verde-limão'";
    private static final String NA_SEXTA_ANTES_DAS_22H50 =
            "c.data_hora >= '2026-11-13' AND c.data_hora < '2026-11-13 22:50'";
    private static final String NO_ALMOCO_DE_QUARTA =
            "data_hora BETWEEN '2026-11-11 12:00' AND '2026-11-11 13:00'";
    private static final String SUSPEITOS = "p.nome IN ('Diego Fontes', 'Murilo Tavares', 'Renata Kobayashi')";
    private static final String SEMANA_DO_EVENTO = "a.data_hora >= '2026-11-09' AND a.data_hora < '2026-11-16'";

    @Autowired
    @Qualifier("caso")
    JdbcClient caso;

    // ------------------------------------------------------------- fase 1

    @Test
    void fase1_quatroCrachasEntraramNaSalaEntre22hE23h() {
        assertThat(crachasNaSala("resultado = 'liberado' AND data_hora BETWEEN '2026-11-13 22:00' AND '2026-11-13 23:00'"))
                .containsExactly("BZ-0001", "BZ-0256", "BZ-0315", "BZ-0777");
    }

    @Test
    void fase1_armadilhas() {
        assertThat(crachasNaSala("resultado = 'liberado' AND data_hora::time BETWEEN '22:00' AND '23:00'"))
                .containsExactly("BZ-0001", "BZ-0190", "BZ-0256", "BZ-0315", "BZ-0777");
        assertThat(crachasNaSala("resultado = 'liberado' AND data_hora::date = '2026-11-13' "
                + "AND EXTRACT(HOUR FROM data_hora) BETWEEN 22 AND 23"))
                .containsExactly("BZ-0001", "BZ-0190", "BZ-0256", "BZ-0315", "BZ-0777");
        assertThat(crachasNaSala("data_hora BETWEEN '2026-11-13 22:00' AND '2026-11-13 23:00'"))
                .containsExactly("BZ-0001", "BZ-0256", "BZ-0315", "BZ-0777", "BZ-1080");
        assertThat(lista("""
                SELECT DISTINCT cracha FROM acessos
                WHERE local LIKE '%Sala%' AND resultado = 'liberado'
                  AND data_hora BETWEEN '2026-11-13 22:00' AND '2026-11-13 23:00'
                ORDER BY cracha
                """)).containsExactly("BZ-0001", "BZ-0256", "BZ-0315", "BZ-0777", "BZ-0779");
        assertThat(lista("SELECT cracha FROM acessos WHERE local = 'Sala do Trofeu'")).isEmpty();
        assertThat(lista("SELECT cracha FROM acessos WHERE data_hora = '2026-11-13'")).isEmpty();
    }

    // ------------------------------------------------------------- fase 2

    @Test
    void fase2_oLadraoUsouOCrachaDoOtavio() {
        List<String> depoimentos = lista("""
                SELECT p.nome || ': ' || d.texto
                FROM acessos a
                JOIN pessoas p     ON p.cracha = a.cracha
                JOIN depoimentos d ON d.pessoa_id = p.id
                WHERE a.local = 'Sala do Troféu' AND a.resultado = 'liberado'
                  AND a.data_hora BETWEEN '2026-11-13 22:00' AND '2026-11-13 23:00'
                ORDER BY a.data_hora, d.data_hora
                """);
        assertThat(depoimentos).extracting(texto -> texto.substring(0, texto.indexOf(':')))
                .containsOnly("Cíntia Moraes", "Heitor Vasconcelos", "Zuleide Santos", "Otávio Prates");
        // A Zuleide viu o pato às 22h35...
        assertThat(depoimentos).anyMatch(texto -> texto.startsWith("Zuleide Santos: Entrei às 22h35")
                && texto.contains("O pato estava lá"));
        // ...e depois dela só um crachá entrou na sala: o do Otávio, que perdeu o crachá na quarta
        assertThat(crachasNaSala("resultado = 'liberado' AND data_hora > '2026-11-13 22:35:48' "
                + "AND data_hora <= '2026-11-13 23:00'")).containsExactly("BZ-0256");
        assertThat(lista("SELECT nome FROM pessoas WHERE cracha = 'BZ-0256'")).containsExactly("Otávio Prates");
        assertThat(depoimentos).anyMatch(texto -> texto.startsWith("Otávio Prates: Lembrei de uma coisa: meu crachá sumiu"));
    }

    @Test
    void fase2_armadilhaDeJuntarPeloIdErrado() {
        assertThat(lista("""
                SELECT p.nome FROM acessos a JOIN pessoas p ON p.id = a.id
                WHERE a.local = 'Sala do Troféu' AND a.resultado = 'liberado'
                  AND a.data_hora BETWEEN '2026-11-13 22:00' AND '2026-11-13 23:00'
                """)).isEmpty();
    }

    // ------------------------------------------------------------- fase 3

    @Test
    void fase3_tresPessoasPodemTerCompradoAMochila() {
        String testemunha = lista("""
                SELECT d.texto FROM depoimentos d JOIN pessoas p ON p.id = d.pessoa_id
                WHERE p.nome = 'Kauê Andrade' AND d.texto ILIKE '%mochila%'
                """).getFirst();
        assertThat(testemunha).contains("22h50", "verde-limão", "Loja Oficial", "Sexta-feira 13");

        assertThat(compradores(MOCHILA + " AND " + NA_SEXTA_ANTES_DAS_22H50, NO_ALMOCO_DE_QUARTA))
                .containsExactly("Diego Fontes", "Murilo Tavares", "Renata Kobayashi");
        // Pelo preço da promoção, também dá
        assertThat(compradores("c.valor = 113.13 AND c.data_hora < '2026-11-13 22:50'", NO_ALMOCO_DE_QUARTA))
                .containsExactly("Diego Fontes", "Murilo Tavares", "Renata Kobayashi");
    }

    @Test
    void fase3_armadilhas() {
        assertThat(compradores(MOCHILA + " AND c.data_hora = '2026-11-13'", NO_ALMOCO_DE_QUARTA)).isEmpty();
        assertThat(compradores(MOCHILA + " AND c.data_hora::date = '2026-11-13'", NO_ALMOCO_DE_QUARTA))
                .containsExactly("Bianca Torres", "Diego Fontes", "Murilo Tavares", "Renata Kobayashi");
        assertThat(compradores(MOCHILA + " AND c.data_hora < '2026-11-13 22:50'", NO_ALMOCO_DE_QUARTA))
                .containsExactly("Diego Fontes", "Letícia Campos", "Murilo Tavares", "Renata Kobayashi", "Tânia Ribeiro");
        assertThat(compradores(MOCHILA + " AND " + NA_SEXTA_ANTES_DAS_22H50, "true"))
                .containsExactly("Diego Fontes", "Gustavo Lemos", "Murilo Tavares", "Paula Reis", "Renata Kobayashi");
        assertThat(compradores("c.produto ILIKE '%mochila%' AND " + NA_SEXTA_ANTES_DAS_22H50, NO_ALMOCO_DE_QUARTA))
                .containsExactly("Caio Mendes", "Diego Fontes", "Murilo Tavares", "Renata Kobayashi");
        assertThat(compradores("c.produto ILIKE '%verde-limão%' AND " + NA_SEXTA_ANTES_DAS_22H50, NO_ALMOCO_DE_QUARTA))
                .containsExactly("Diego Fontes", "Murilo Tavares", "Renata Kobayashi", "Sofia Almeida", "Wesley Amaral");
        // Sem a subconsulta do refeitório, sobram cinco compradores
        assertThat(lista("SELECT DISTINCT p.nome FROM compras c JOIN pessoas p ON p.id = c.pessoa_id WHERE "
                + MOCHILA + " AND " + NA_SEXTA_ANTES_DAS_22H50 + " ORDER BY p.nome"))
                .containsExactly("Diego Fontes", "Gustavo Lemos", "Murilo Tavares", "Paula Reis", "Renata Kobayashi");
    }

    // ------------------------------------------------------------- fase 4

    @Test
    void fase4_muriloFoiQuemMaisEsteveNaSala() {
        assertThat(visitasNaSala("a.resultado = 'liberado' AND " + SEMANA_DO_EVENTO + " AND " + SUSPEITOS))
                .containsExactly(entry("Murilo Tavares", 6), entry("Diego Fontes", 2), entry("Renata Kobayashi", 1));
    }

    @Test
    void fase4_armadilhas() {
        assertThat(visitasNaSala(SEMANA_DO_EVENTO + " AND " + SUSPEITOS))
                .containsExactly(entry("Diego Fontes", 8), entry("Murilo Tavares", 7), entry("Renata Kobayashi", 1));
        assertThat(visitasNaSala("a.resultado = 'liberado' AND " + SUSPEITOS))
                .containsExactly(entry("Renata Kobayashi", 9), entry("Murilo Tavares", 6), entry("Diego Fontes", 2));
        assertThat(visitasNaSala("a.resultado = 'liberado' AND " + SEMANA_DO_EVENTO).entrySet())
                .first().isEqualTo(entry("Valdemar Rocha", 15));
    }

    @Test
    void consultaUnicaResolveOCaso() {
        assertThat(lista("""
                SELECT p.nome
                FROM acessos a
                JOIN pessoas p ON p.cracha = a.cracha
                WHERE a.local = 'Sala do Troféu'
                  AND a.resultado = 'liberado'
                  AND a.data_hora >= '2026-11-09' AND a.data_hora < '2026-11-16'
                  AND p.id IN (SELECT pessoa_id
                               FROM compras
                               WHERE produto = 'Mochila Bug Zero verde-limão'
                                 AND data_hora >= '2026-11-13' AND data_hora < '2026-11-13 22:50')
                  AND p.cracha IN (SELECT cracha
                                   FROM acessos
                                   WHERE local = 'Refeitório'
                                     AND data_hora BETWEEN '2026-11-11 12:00' AND '2026-11-11 13:00')
                GROUP BY p.nome
                ORDER BY COUNT(*) DESC
                LIMIT 1
                """)).containsExactly("Murilo Tavares");
    }

    // ------------------------------------------- regras de 04-dados-do-caso.md

    @Test
    void regrasDosDadosDeDistracao() {
        // 1. Na sala, na sexta entre 22h e 23h, só os 6 registros da história, e nada na hora exata
        assertThat(contar("SELECT count(*) FROM acessos WHERE local = 'Sala do Troféu' "
                + "AND data_hora BETWEEN '2026-11-13 22:00' AND '2026-11-13 23:00'")).isEqualTo(6);
        assertThat(contar("SELECT count(*) FROM acessos WHERE local = 'Sala do Troféu' "
                + "AND data_hora IN ('2026-11-13 22:00:00', '2026-11-13 23:00:00')")).isZero();
        // 2. Participante só entra na sala das 8h às 21h59; a equipe do evento nunca é barrada
        assertThat(contar("SELECT count(*) FROM acessos WHERE cracha LIKE 'BZ-1%' AND local = 'Sala do Troféu' "
                + "AND resultado = 'liberado' AND (data_hora::time < '08:00' OR data_hora::time >= '22:00')")).isZero();
        assertThat(contar("SELECT count(*) FROM acessos WHERE cracha LIKE 'BZ-0%' AND resultado = 'negado'")).isZero();
        // 3. O crachá do Otávio fica parado de quarta, 12h31, até o furto
        assertThat(contar("SELECT count(*) FROM acessos WHERE cracha = 'BZ-0256' "
                + "AND data_hora > '2026-11-11 12:31:07' AND data_hora < '2026-11-13 22:46:19'")).isZero();
        // 5. A resposta da fase 3 não depende da janela do almoço
        assertThat(compradores(MOCHILA + " AND " + NA_SEXTA_ANTES_DAS_22H50, "data_hora::date = '2026-11-11'"))
                .containsExactly("Diego Fontes", "Murilo Tavares", "Renata Kobayashi");
        // 6. O preço da promoção só aparece na mochila verde-limão da sexta
        assertThat(contar("SELECT count(*) FROM compras WHERE valor = 113.13 "
                + "AND NOT (produto = 'Mochila Bug Zero verde-limão' AND data_hora::date = '2026-11-13')")).isZero();
    }

    // --------------------------------------------------------- ajudantes

    private List<String> lista(String sql) {
        return caso.sql(sql).query(String.class).list();
    }

    private int contar(String sql) {
        return caso.sql(sql).query(Integer.class).single();
    }

    private List<String> crachasNaSala(String filtro) {
        return lista("SELECT DISTINCT cracha FROM acessos WHERE local = 'Sala do Troféu' AND " + filtro
                + " ORDER BY cracha");
    }

    private List<String> compradores(String filtroDaCompra, String filtroDoRefeitorio) {
        return lista("""
                SELECT DISTINCT p.nome
                FROM compras c
                JOIN pessoas p ON p.id = c.pessoa_id
                WHERE %s
                  AND p.cracha IN (SELECT cracha FROM acessos WHERE local = 'Refeitório' AND %s)
                ORDER BY p.nome
                """.formatted(filtroDaCompra, filtroDoRefeitorio));
    }

    private Map<String, Integer> visitasNaSala(String filtro) {
        Map<String, Integer> visitas = new LinkedHashMap<>();
        caso.sql("""
                SELECT p.nome, COUNT(*) AS visitas
                FROM acessos a
                JOIN pessoas p ON p.cracha = a.cracha
                WHERE a.local = 'Sala do Troféu' AND %s
                GROUP BY p.nome
                ORDER BY visitas DESC, p.nome
                """.formatted(filtro))
                .query((linha, numero) -> visitas.put(linha.getString("nome"), linha.getInt("visitas")))
                .list();
        return visitas;
    }
}
