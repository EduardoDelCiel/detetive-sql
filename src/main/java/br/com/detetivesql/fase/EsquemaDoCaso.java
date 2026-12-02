package br.com.detetivesql.fase;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * O esquema das tabelas de um caso (colunas, tipos e descrições), lido direto
 * do banco do caso, no schema do caso. Assim a tela mostra o esquema sem gastar
 * consultas do jogador, e ele nunca fica diferente do banco.
 *
 * <p>O esquema não muda com o jogo rodando (o Flyway cria tudo na subida), então
 * cada lista de tabelas é lida do catálogo do banco uma vez só e depois sai da
 * memória.
 */
@Component
class EsquemaDoCaso {

    private final JdbcClient caso;
    private final Map<List<String>, List<Tabela>> jaLidos = new ConcurrentHashMap<>();  // o schema e as tabelas

    EsquemaDoCaso(@Qualifier("caso") JdbcClient caso) {
        this.caso = caso;
    }

    /** As tabelas, na ordem pedida, do schema do caso. */
    List<Tabela> das(String esquema, List<String> nomes) {
        List<String> chave = new ArrayList<>();
        chave.add(esquema);
        chave.addAll(nomes);
        return jaLidos.computeIfAbsent(List.copyOf(chave), lida -> lerDoBanco(esquema, nomes));
    }

    private List<Tabela> lerDoBanco(String esquema, List<String> nomes) {
        Map<String, List<Coluna>> colunas = caso.sql("""
                        SELECT c.table_name, c.column_name, c.data_type,
                               col_description(format('%I.%I', c.table_schema, c.table_name)::regclass,
                                               c.ordinal_position) AS descricao
                        FROM information_schema.columns c
                        WHERE c.table_schema = :esquema AND c.table_name IN (:nomes)
                        ORDER BY c.table_name, c.ordinal_position
                        """)
                .param("esquema", esquema)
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
                        WHERE relnamespace = cast(:esquema AS regnamespace) AND relname IN (:nomes)
                        """)
                .param("esquema", esquema)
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
