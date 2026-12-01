package br.com.detetivesql.fase;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

import br.com.detetivesql.jogador.Jogador;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** As fases e o progresso de cada jogador, no banco do sistema. */
@Repository
public class Fases {

    private final JdbcClient sistema;

    Fases(JdbcClient sistema) {
        this.sistema = sistema;
    }

    /** A fase que o jogador está jogando agora. Vazio quando ele já resolveu o caso. */
    public Optional<Fase> atualDo(Jogador jogador) {
        return sistema.sql("""
                        SELECT f.* FROM fases f JOIN progresso p ON p.fase = f.numero
                        WHERE p.jogador_id = ? AND p.concluida_em IS NULL
                        """)
                .params(jogador.id())
                .query(Fases::fase)
                .optional();
    }

    /** Quantas consultas o jogador já mandou, deram certo ou não. */
    long consultasDo(Jogador jogador) {
        return sistema.sql("SELECT count(*) FROM consultas WHERE jogador_id = ?")
                .params(jogador.id())
                .query(Long.class)
                .single();
    }

    /** O texto do fim do caso, que conta a solução. Só vai para quem já resolveu. */
    String epilogo() {
        return sistema.sql("SELECT epilogo FROM caso WHERE id = 1").query(String.class).single();
    }

    /**
     * Conclui a fase e libera a próxima. Se era a última, grava o horário do
     * fim do caso. Devolve se o caso terminou.
     */
    boolean concluir(Jogador jogador, Fase fase) {
        int concluidas = sistema.sql("""
                        UPDATE progresso SET concluida_em = now()
                        WHERE jogador_id = ? AND fase = ? AND concluida_em IS NULL
                        """)
                .params(jogador.id(), fase.numero())
                .update();
        if (concluidas == 0) {
            return false;       // um pedido igual, ao mesmo tempo, chegou antes
        }
        Optional<Integer> proxima = sistema.sql("SELECT numero FROM fases WHERE numero > ? ORDER BY numero LIMIT 1")
                .params(fase.numero())
                .query(Integer.class)
                .optional();
        if (proxima.isPresent()) {
            sistema.sql("INSERT INTO progresso (jogador_id, fase) VALUES (?, ?)")
                    .params(jogador.id(), proxima.get())
                    .update();
            return false;
        }
        sistema.sql("UPDATE jogadores SET terminou_em = now() WHERE id = ?").params(jogador.id()).update();
        return true;
    }

    private static Fase fase(ResultSet linha, int numero) throws SQLException {
        return new Fase(linha.getInt("numero"), linha.getString("titulo"), linha.getString("conceito"),
                linha.getString("pista"), List.of((String[]) linha.getArray("tabelas").getArray()),
                linha.getString("tipo_resposta"), linha.getBoolean("resposta_lista"), linha.getString("resposta_hash"));
    }
}
