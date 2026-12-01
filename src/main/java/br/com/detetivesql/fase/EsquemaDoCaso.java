package br.com.detetivesql.fase;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * O esquema das tabelas do caso (colunas, tipos e descrições), lido direto do
 * banco do caso. Assim a tela mostra o esquema sem gastar consultas do jogador,
 * e ele nunca fica diferente do banco.
 */
@Component
class EsquemaDoCaso {

    private final JdbcClient caso;

    EsquemaDoCaso(@Qualifier("caso") JdbcClient caso) {
        this.caso = caso;
    }

    List<Tabela> das(List<String> nomes) {
        Map<String, List<Coluna>> colunas = caso.sql("""
                        SELECT c.table_name, c.column_name, c.data_type,
                               col_description(format('%I.%I', c.table_schema, c.table_name)::regclass,
                                               c.ordinal_position) AS descricao
                        FROM information_schema.columns c
                        WHERE c.table_schema = 'public' AND c.table_name IN (:nomes)
                        ORDER BY c.table_name, c.ordinal_position
                        """)
                .param("nomes", nomes)
                .query((linha, numero) -> Map.entry(linha.getString("table_name"),
                        new Coluna(linha.getString("column_name"), linha.getString("data_type"),
                                linha.getString("descricao"))))
                .list()
                .stream()
                .collect(Collectors.groupingBy(Map.Entry::getKey, LinkedHashMap::new,
                        Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
        Map<String, String> descricoes = new LinkedHashMap<>();
        caso.sql("""
                        SELECT relname, obj_description(oid, 'pg_class') AS descricao FROM pg_class
                        WHERE relnamespace = 'public'::regnamespace AND relname IN (:nomes)
                        """)
                .param("nomes", nomes)
                .query((linha, numero) -> descricoes.put(linha.getString("relname"), linha.getString("descricao")))
                .list();
        return nomes.stream()
                .map(nome -> new Tabela(nome, descricoes.get(nome), colunas.getOrDefault(nome, List.of())))
                .toList();
    }

    record Tabela(String nome, String descricao, List<Coluna> colunas) {
    }

    record Coluna(String nome, String tipo, String descricao) {
    }
}
