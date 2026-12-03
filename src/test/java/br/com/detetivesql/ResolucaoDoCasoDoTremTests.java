package br.com.detetivesql;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import br.com.detetivesql.consulta.ExecutorDeConsultas;
import br.com.detetivesql.consulta.ResultadoDaConsulta;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;

/**
 * Resolve o caso 4, "Morte no Expresso Aurora", usando só SQL, do jeito que o
 * jogador joga: pelo ExecutorDeConsultas, com o usuário somente leitura e o
 * schema trem no search_path. Assim o teste também confere que o jogador lê
 * as tabelas do trem.
 *
 * <p>As consultas e as armadilhas são as de
 * docs/planejamento/07-caso-4-morte-no-expresso-aurora.md. Cada fase precisa
 * levar a uma única resposta, e cada armadilha, à resposta errada que o
 * documento diz.
 */
class ResolucaoDoCasoDoTremTests extends TesteComBancoDeDados {

    private static final List<String> TABELAS =
            List.of("pessoas", "bilhetes", "paradas", "consumos", "pedidos", "fechaduras", "cabines");
    /** Cada bilhete com a estação de embarque e a de desembarque: a tabela paradas entra duas vezes. */
    private static final String BILHETES_E_PARADAS = """
            bilhetes b
            JOIN pessoas p ON p.id = b.pessoa_id
            JOIN paradas embarque ON embarque.estacao = b.origem
            JOIN paradas desembarque ON desembarque.estacao = b.destino""";
    private static final String A_BORDO_NA_HORA_DA_MORTE =
            "embarque.partida <= '2026-12-05 22:12' AND desembarque.chegada >= '2026-12-05 22:12'";
    /** A resposta da fase 1. */
    private static final String CONVIDADOS_A_BORDO =
            "'Bruno Kessler', 'Celeste Andrade', 'Lívia Prado', 'Rodrigo Pimenta', 'Vera Matos'";
    /** Da entrega do chocolate até a morte. */
    private static final String JANELA = "'2026-12-05 21:51:40' AND '2026-12-05 22:12'";
    private static final String TROCOU_DE_CABINE = """
            SELECT p.nome FROM pessoas p
            JOIN bilhetes b ON b.pessoa_id = p.id
            WHERE EXISTS (SELECT 1 FROM fechaduras f WHERE f.pessoa_id = p.id AND f.cabine <> b.cabine)""";
    /** A cabine c e a vizinha, que divide a porta interna com ela. */
    private static final String CABINE_E_VIZINHA = """
            cabines c
            JOIN cabines vizinha ON vizinha.porta_interna = c.porta_interna AND vizinha.numero <> c.numero""";

    @Autowired
    ExecutorDeConsultas executor;

    // ------------------------------------------------------------- fase 1

    @Test
    void fase1_cincoConvidadosEstavamABordoAs22h12() {
        assertThat(convidados(A_BORDO_NA_HORA_DA_MORTE))
                .containsExactly("Bruno Kessler", "Celeste Andrade", "Lívia Prado", "Rodrigo Pimenta", "Vera Matos");
        // Com o BETWEEN entre as duas colunas, dá no mesmo
        assertThat(convidados("'2026-12-05 22:12' BETWEEN embarque.partida AND desembarque.chegada")).hasSize(5);
        // O Augusto também estava a bordo, mas é o anfitrião, e não um convidado
        assertThat(lista("SELECT p.papel FROM " + BILHETES_E_PARADAS + " WHERE p.nome = 'Augusto Pimenta' AND "
                + A_BORDO_NA_HORA_DA_MORTE)).containsExactly("anfitrião");
    }

    @Test
    void fase1_armadilhas() {
        // Só com o embarque, entra o Fausto, que desceu em Campo Alegre às 20h40
        assertThat(convidados("embarque.partida <= '2026-12-05 22:12'")).hasSize(6).contains("Fausto Lemos");
        // Só com o desembarque, entra a Helena, que embarcou em Serra Azul às 23h40
        assertThat(convidados("desembarque.chegada >= '2026-12-05 22:12'")).hasSize(6).contains("Helena Pimenta");
        // Com a chegada da estação de embarque, some quem embarcou na primeira estação: lá a chegada é NULL
        assertThat(convidados("embarque.chegada <= '2026-12-05 22:12' AND desembarque.chegada >= '2026-12-05 22:12'"))
                .containsExactly("Bruno Kessler");
        // Sem o papel, vem o trem inteiro
        assertThat(contar("SELECT count(*) FROM " + BILHETES_E_PARADAS + " WHERE " + A_BORDO_NA_HORA_DA_MORTE))
                .isEqualTo(60);
    }

    // ------------------------------------------------------------- fase 2

    @Test
    void fase2_tresConvidadosSemAlibi() {
        assertThat(semAlibi(JANELA)).containsExactly("Celeste Andrade", "Lívia Prado", "Rodrigo Pimenta");
        // A janela começa na entrega do chocolate, que está em pedidos
        assertThat(lista("SELECT entregue_em FROM pedidos WHERE cabine = 7 AND item = 'Chocolate quente'"))
                .containsExactly("2026-12-05 21:51:40");
        // Com a hora da entrega tirada de pedidos e o "a bordo" da fase 1, numa consulta só, dá no mesmo
        assertThat(lista("""
                SELECT p.nome FROM %s
                WHERE p.papel = 'convidado' AND %s
                  AND NOT EXISTS (SELECT 1 FROM consumos c JOIN pedidos pd ON pd.cabine = 7
                                  WHERE c.pessoa_id = p.id AND pd.item = 'Chocolate quente'
                                    AND c.data_hora BETWEEN pd.entregue_em AND '2026-12-05 22:12')
                ORDER BY p.nome
                """.formatted(BILHETES_E_PARADAS, A_BORDO_NA_HORA_DA_MORTE)))
                .containsExactly("Celeste Andrade", "Lívia Prado", "Rodrigo Pimenta");
    }

    @Test
    void fase2_armadilhas() {
        // O NOT IN não acha ninguém: quem pagou em dinheiro deixa um NULL na lista
        assertThat(contar("SELECT count(*) FROM pessoas WHERE nome IN (" + CONVIDADOS_A_BORDO + ") AND id NOT IN "
                + "(SELECT pessoa_id FROM consumos WHERE data_hora BETWEEN " + JANELA + ")")).isZero();
        assertThat(contar("SELECT count(*) FROM consumos WHERE pessoa_id IS NULL AND data_hora BETWEEN " + JANELA))
                .isPositive();
        // Contando desde o pedido, e não desde a entrega, a água das 21h48 vira álibi da Lívia
        assertThat(semAlibi("'2026-12-05 21:45:10' AND '2026-12-05 22:12'"))
                .containsExactly("Celeste Andrade", "Rodrigo Pimenta");
        // Com EXISTS no lugar do NOT EXISTS, vêm os que têm álibi
        assertThat(lista("SELECT p.nome FROM pessoas p WHERE p.nome IN (" + CONVIDADOS_A_BORDO + ") AND EXISTS "
                + "(SELECT 1 FROM consumos c WHERE c.pessoa_id = p.id AND c.data_hora BETWEEN " + JANELA
                + ") ORDER BY p.nome")).containsExactly("Bruno Kessler", "Vera Matos");
        // Sem o filtro de quem estava a bordo, entram o Fausto e a Helena
        assertThat(lista("SELECT p.nome FROM pessoas p WHERE p.papel = 'convidado' AND NOT EXISTS "
                + "(SELECT 1 FROM consumos c WHERE c.pessoa_id = p.id AND c.data_hora BETWEEN " + JANELA
                + ") ORDER BY p.nome"))
                .containsExactly("Celeste Andrade", "Fausto Lemos", "Helena Pimenta", "Lívia Prado", "Rodrigo Pimenta");
        // A noite teve outro chocolate quente, na cabine 13: sem a cabine, a hora da entrega fica errada
        assertThat(lista("SELECT cabine FROM pedidos WHERE item = 'Chocolate quente' ORDER BY cabine"))
                .containsExactly("7", "13");
    }

    // ------------------------------------------------------------- fase 3

    @Test
    void fase3_aCelesteEORodrigoTrocaramDeCabine() {
        assertThat(lista(TROCOU_DE_CABINE + " AND p.papel = 'convidado' ORDER BY p.nome"))
                .containsExactly("Celeste Andrade", "Rodrigo Pimenta");
        // O cartão da Celeste abre a 8, a cabine do bilhete do Rodrigo, e o dele abre a 11, a do bilhete dela
        assertThat(lista("""
                SELECT DISTINCT p.nome || ' ' || b.cabine || ' ' || f.cabine FROM fechaduras f
                JOIN pessoas p ON p.id = f.pessoa_id JOIN bilhetes b ON b.pessoa_id = p.id
                WHERE f.cabine <> b.cabine AND p.papel = 'convidado' ORDER BY 1
                """)).containsExactly("Celeste Andrade 11 8", "Rodrigo Pimenta 8 11");
    }

    @Test
    void fase3_armadilhas() {
        // Sem o papel, entra o outro par que trocou de cabine, no vagão 3
        assertThat(lista(TROCOU_DE_CABINE + " ORDER BY p.nome"))
                .containsExactly("Celeste Andrade", "Ernesto Guimarães", "Judite Siqueira", "Rodrigo Pimenta");
        // Com = no lugar do <>, vêm os convidados que abriram a cabine do próprio bilhete
        assertThat(lista(TROCOU_DE_CABINE.replace("<>", "=") + " AND p.papel = 'convidado' ORDER BY p.nome"))
                .containsExactly("Bruno Kessler", "Helena Pimenta", "Lívia Prado", "Vera Matos");
        // Com JOIN em vez de EXISTS, cada porta aberta vira uma linha: a Celeste e o Rodrigo aparecem três vezes
        assertThat(lista("SELECT p.nome FROM fechaduras f JOIN pessoas p ON p.id = f.pessoa_id "
                + "JOIN bilhetes b ON b.pessoa_id = p.id WHERE f.cabine <> b.cabine AND p.papel = 'convidado'"))
                .hasSize(6).containsOnly("Celeste Andrade", "Rodrigo Pimenta");
    }

    // ------------------------------------------------------------- fase 4

    @Test
    void fase4_aCelesteFoiAUltimaAEntrarNaCabineVizinha() {
        assertThat(lista("SELECT vizinha.numero FROM " + CABINE_E_VIZINHA + " WHERE c.numero = 7")).containsExactly("8");
        assertThat(ultimaAEntrar(CABINE_E_VIZINHA, "AND f.data_hora < '2026-12-05 22:12'"))
                .isEqualTo("Celeste Andrade 2026-12-05 21:28:05");
        // Depois que ela entrou, só o Augusto e o Tobias, com o chocolate, abriram a 7 ou a 8 por fora até a morte
        assertThat(lista("""
                SELECT p.nome || ' ' || f.cabine || ' ' || f.data_hora FROM fechaduras f
                JOIN pessoas p ON p.id = f.pessoa_id
                WHERE f.cabine IN (7, 8) AND f.data_hora BETWEEN '2026-12-05 21:28:05' AND '2026-12-05 22:12'
                ORDER BY f.data_hora
                """)).containsExactly("Celeste Andrade 8 2026-12-05 21:28:05", "Augusto Pimenta 7 2026-12-05 21:32:40",
                "Tobias Ferraz 7 2026-12-05 21:51:25");
    }

    @Test
    void fase4_armadilhas() {
        // Sem o <>, a própria cabine 7 entra, e o último a entrar é o Tobias, com o chocolate
        assertThat(ultimaAEntrar("cabines c JOIN cabines vizinha ON vizinha.porta_interna = c.porta_interna",
                "AND f.data_hora < '2026-12-05 22:12'")).isEqualTo("Tobias Ferraz 2026-12-05 21:51:25");
        // Sem a hora da morte, o último é o Tobias, com o café da manhã
        assertThat(ultimaAEntrar(CABINE_E_VIZINHA, "")).isEqualTo("Tobias Ferraz 2026-12-06 06:20:10");
        // Pelo bilhete, a cabine 8 é do Rodrigo
        assertThat(lista("SELECT p.nome FROM bilhetes b JOIN pessoas p ON p.id = b.pessoa_id WHERE b.cabine = 8"))
                .containsExactly("Rodrigo Pimenta");
        // Entre a entrega e a morte, ninguém abriu a cabine 8 por fora: ela já estava lá dentro
        assertThat(contar("SELECT count(*) FROM fechaduras WHERE cabine = 8 AND data_hora BETWEEN " + JANELA)).isZero();
    }

    @Test
    void consultaUnicaResolveOCaso() {
        // A bordo, sem álibi e com o cartão da cabine vizinha da 7, no lugar da do bilhete
        assertThat(lista("""
                WITH a_bordo AS (
                    SELECT p.id, p.nome, b.cabine FROM %s
                    WHERE p.papel = 'convidado' AND %s
                )
                SELECT a.nome FROM a_bordo a
                WHERE NOT EXISTS (SELECT 1 FROM consumos c WHERE c.pessoa_id = a.id AND c.data_hora BETWEEN %s)
                  AND EXISTS (SELECT 1 FROM fechaduras f
                              JOIN cabines vizinha ON vizinha.numero = f.cabine
                              JOIN cabines c ON c.porta_interna = vizinha.porta_interna AND c.numero <> vizinha.numero
                              WHERE f.pessoa_id = a.id AND f.cabine <> a.cabine AND c.numero = 7)
                """.formatted(BILHETES_E_PARADAS, A_BORDO_NA_HORA_DA_MORTE, JANELA))).containsExactly("Celeste Andrade");
    }

    // --------------------------------- regras dos dados (veja o gerador)

    @Test
    void regrasDosDadosDeDistracao() {
        // 1. A cabine 7 só foi aberta pelo Augusto e pelo Tobias; a 8, só pela Celeste e pelo Tobias
        assertThat(quemAbriu(7)).containsExactly("Augusto Pimenta", "Tobias Ferraz");
        assertThat(quemAbriu(8)).containsExactly("Celeste Andrade", "Tobias Ferraz");
        // 2. Doze consumos pagos em dinheiro, sem nome
        assertThat(contar("SELECT count(*) FROM consumos WHERE pessoa_id IS NULL")).isEqualTo(12);
        // 3. Os cartões-mestre: o Tobias só abre o vagão 2, a Rosana só o 3, e o chefe do trem só a 19, para o
        //    passageiro que perdeu o cartão
        assertThat(lista("""
                SELECT DISTINCT p.nome || ' ' || c.vagao FROM fechaduras f JOIN pessoas p ON p.id = f.pessoa_id
                JOIN cabines c ON c.numero = f.cabine WHERE p.papel = 'tripulação' ORDER BY 1
                """)).containsExactly("Rosana Paixão 3", "Tobias Ferraz 2", "Valdomiro Teles 3");
        assertThat(lista("SELECT f.cabine FROM fechaduras f JOIN pessoas p ON p.id = f.pessoa_id "
                + "WHERE p.nome = 'Valdomiro Teles'")).containsExactly("19");
        // 4. Nada do Augusto depois da morte
        assertThat(contar("""
                SELECT count(*) FROM pessoas p
                WHERE p.nome = 'Augusto Pimenta'
                  AND (EXISTS (SELECT 1 FROM consumos c WHERE c.pessoa_id = p.id AND c.data_hora > '2026-12-05 22:12')
                       OR EXISTS (SELECT 1 FROM fechaduras f WHERE f.pessoa_id = p.id AND f.data_hora > '2026-12-05 22:12'))
                """)).isZero();
    }

    @Test
    void regrasDeCoerencia() {
        // 1. Quem paga ou abre uma porta está a bordo
        for (String tabela : List.of("consumos", "fechaduras")) {
            assertThat(contar("""
                    SELECT count(*) FROM %s x
                    JOIN bilhetes b ON b.pessoa_id = x.pessoa_id
                    JOIN paradas embarque ON embarque.estacao = b.origem
                    JOIN paradas desembarque ON desembarque.estacao = b.destino
                    WHERE x.data_hora NOT BETWEEN embarque.partida AND desembarque.chegada
                    """.formatted(tabela))).isZero();
        }
        assertThat(contar("SELECT count(*) FROM consumos c WHERE c.pessoa_id IS NOT NULL "
                + "AND NOT EXISTS (SELECT 1 FROM bilhetes b WHERE b.pessoa_id = c.pessoa_id)")).isZero();
        // 2. O vagão-restaurante abre das 19h à 1h e das 6h às 6h55
        assertThat(contar("SELECT count(*) FROM consumos WHERE NOT (data_hora BETWEEN '2026-12-05 19:00' AND "
                + "'2026-12-06 01:00' OR data_hora BETWEEN '2026-12-06 06:00' AND '2026-12-06 06:55')")).isZero();
        // 3. Cada entrega de pedido abriu a porta 15 segundos antes, com o cartão do comissário
        assertThat(contar("""
                SELECT count(*) FROM pedidos pd
                WHERE NOT EXISTS (SELECT 1 FROM fechaduras f
                                  WHERE f.cabine = pd.cabine AND f.pessoa_id = pd.entregue_por
                                    AND f.data_hora = pd.entregue_em - INTERVAL '15 seconds')
                """)).isZero();
        // 4. Cada passageiro tem uma passagem só, e a poltrona não tem cabine
        assertThat(contar("SELECT count(*) - count(DISTINCT pessoa_id) FROM bilhetes")).isZero();
        assertThat(lista("SELECT DISTINCT p.nome FROM bilhetes b JOIN pessoas p ON p.id = b.pessoa_id "
                + "WHERE b.cabine IS NULL AND p.papel = 'convidado'")).containsExactly("Fausto Lemos");
        // 5. Ninguém da tripulação tem passagem
        assertThat(contar("SELECT count(*) FROM bilhetes b JOIN pessoas p ON p.id = b.pessoa_id "
                + "WHERE p.papel = 'tripulação'")).isZero();
    }

    // --------------------------------------------------------- ajudantes

    /** Roda o SQL como o jogador, no schema do caso 4, e devolve a primeira coluna como texto. */
    private List<String> lista(String sql) {
        ResultadoDaConsulta resultado = executor.executar(sql, "trem", TABELAS);
        assertThat(resultado.cortado()).isFalse();
        return resultado.linhas().stream().map(linha -> String.valueOf(linha.getFirst())).toList();
    }

    private int contar(String sql) {
        return Integer.parseInt(lista(sql).getFirst());
    }

    /** Os convidados cujo bilhete passa no filtro, em ordem alfabética. */
    private List<String> convidados(String filtro) {
        return lista("SELECT p.nome FROM " + BILHETES_E_PARADAS + " WHERE p.papel = 'convidado' AND " + filtro
                + " ORDER BY p.nome");
    }

    /** Os convidados a bordo sem nenhum consumo na janela, em ordem alfabética. */
    private List<String> semAlibi(String janela) {
        return lista("SELECT p.nome FROM pessoas p WHERE p.nome IN (" + CONVIDADOS_A_BORDO + ") AND NOT EXISTS "
                + "(SELECT 1 FROM consumos c WHERE c.pessoa_id = p.id AND c.data_hora BETWEEN " + janela
                + ") ORDER BY p.nome");
    }

    /** A última porta aberta nas cabines da junção, a partir da cabine 7, como "nome data_hora". */
    private String ultimaAEntrar(String cabines, String filtro) {
        return lista("SELECT p.nome || ' ' || f.data_hora FROM " + cabines
                + " JOIN fechaduras f ON f.cabine = vizinha.numero JOIN pessoas p ON p.id = f.pessoa_id"
                + " WHERE c.numero = 7 " + filtro + " ORDER BY f.data_hora DESC LIMIT 1").getFirst();
    }

    private List<String> quemAbriu(int cabine) {
        return lista("SELECT DISTINCT p.nome FROM fechaduras f JOIN pessoas p ON p.id = f.pessoa_id "
                + "WHERE f.cabine = " + cabine + " ORDER BY p.nome");
    }
}
