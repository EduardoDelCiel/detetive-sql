package br.com.detetivesql.fase;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

import br.com.detetivesql.jogador.Jogador;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** As fases de cada caso e o progresso de cada jogador, na tentativa atual, no banco do sistema. */
@Repository
public class Fases {

    private final JdbcClient sistema;

    Fases(JdbcClient sistema) {
        this.sistema = sistema;
    }

    /** A fase que o jogador está jogando agora. Vazio quando ele já resolveu o caso nesta tentativa. */
    public Optional<Fase> atualDo(Jogador jogador) {
        return sistema.sql("""
                        SELECT f.* FROM fases f JOIN progresso p ON p.fase = f.numero
                        WHERE p.jogador_id = ? AND p.tentativa = ? AND p.concluida_em IS NULL
                        """)
                .params(jogador.id(), jogador.tentativa())
                .query(Fases::fase)
                .optional();
    }

    /** As fases do caso, em ordem, para a trilha do HUD. */
    List<FaseDaTrilha> doCaso(int caso) {
        return sistema.sql("SELECT ordem, conceito FROM fases WHERE caso = ? ORDER BY ordem")
                .params(caso)
                .query(FaseDaTrilha.class)
                .list();
    }

    /**
     * Conclui a fase e libera a próxima do mesmo caso. Se era a última, grava o
     * horário do fim do caso na tentativa. No treino, a tentativa acaba na fase
     * treinada. Devolve se a tentativa terminou.
     */
    boolean concluir(Jogador jogador, Fase fase) {
        int concluidas = sistema.sql("""
                        UPDATE progresso SET concluida_em = now()
                        WHERE jogador_id = ? AND tentativa = ? AND fase = ? AND concluida_em IS NULL
                        """)
                .params(jogador.id(), jogador.tentativa(), fase.numero())
                .update();
        if (concluidas == 0) {
            return false;       // um pedido igual, ao mesmo tempo, chegou antes
        }
        Optional<Integer> proxima = jogador.treino() ? Optional.empty() : sistema.sql("""
                        SELECT numero FROM fases WHERE caso = ? AND ordem > ? ORDER BY ordem LIMIT 1
                        """)
                .params(fase.caso(), fase.ordem())
                .query(Integer.class)
                .optional();
        if (proxima.isPresent()) {
            sistema.sql("INSERT INTO progresso (jogador_id, tentativa, fase) VALUES (?, ?, ?)")
                    .params(jogador.id(), jogador.tentativa(), proxima.get())
                    .update();
            return false;
        }
        sistema.sql("UPDATE tentativas SET terminou_em = now() WHERE jogador_id = ? AND numero = ?")
                .params(jogador.id(), jogador.tentativa())
                .update();
        return true;
    }

    /** Uma fase na trilha do HUD: a posição dela no caso e o conceito de SQL. */
    record FaseDaTrilha(int ordem, String conceito) {
    }

    private static Fase fase(ResultSet linha, int numero) throws SQLException {
        return new Fase(linha.getInt("numero"), linha.getInt("caso"), linha.getInt("ordem"), linha.getString("titulo"),
                linha.getString("conceito"), linha.getString("pista"),
                List.of((String[]) linha.getArray("tabelas").getArray()),
                linha.getString("tipo_resposta"), linha.getBoolean("resposta_lista"), linha.getString("resposta_hash"));
    }
}
