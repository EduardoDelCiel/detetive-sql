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

    private static Fase fase(ResultSet linha, int numero) throws SQLException {
        return new Fase(linha.getInt("numero"), linha.getString("titulo"), linha.getString("conceito"),
                linha.getString("pista"), List.of((String[]) linha.getArray("tabelas").getArray()),
                linha.getString("tipo_resposta"), linha.getBoolean("resposta_lista"), linha.getString("resposta_hash"));
    }
}
