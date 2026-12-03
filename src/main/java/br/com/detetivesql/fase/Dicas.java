package br.com.detetivesql.fase;

import java.util.List;
import java.util.Optional;

import br.com.detetivesql.jogador.Jogador;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** As dicas de cada fase e quais delas cada jogador já abriu na tentativa atual, no banco do sistema. */
@Repository
class Dicas {

    private final JdbcClient sistema;

    Dicas(JdbcClient sistema) {
        this.sistema = sistema;
    }

    /** As dicas da fase que o jogador já abriu, em ordem. */
    List<Dica> abertas(Jogador jogador, int fase) {
        return sistema.sql("""
                        SELECT d.numero, d.texto, d.consulta
                        FROM dicas d
                        JOIN dicas_abertas a ON a.fase = d.fase AND a.numero = d.numero
                        WHERE a.jogador_id = ? AND a.tentativa = ? AND d.fase = ?
                        ORDER BY d.numero
                        """)
                .params(jogador.id(), jogador.tentativa(), fase)
                .query(Dica.class)
                .list();
    }

    Optional<Dica> da(int fase, int numero) {
        return sistema.sql("SELECT numero, texto, consulta FROM dicas WHERE fase = ? AND numero = ?")
                .params(fase, numero)
                .query(Dica.class)
                .optional();
    }

    /** Quantas dicas a fase tem. */
    int total(int fase) {
        return sistema.sql("SELECT count(*) FROM dicas WHERE fase = ?").params(fase).query(Integer.class).single();
    }

    /** Guarda que o jogador abriu a dica. Abrir a mesma dica de novo não conta outra vez. */
    void registrar(Jogador jogador, int fase, int numero) {
        sistema.sql("""
                        INSERT INTO dicas_abertas (jogador_id, tentativa, fase, numero) VALUES (?, ?, ?, ?)
                        ON CONFLICT DO NOTHING
                        """)
                .params(jogador.id(), jogador.tentativa(), fase, numero)
                .update();
    }
}
