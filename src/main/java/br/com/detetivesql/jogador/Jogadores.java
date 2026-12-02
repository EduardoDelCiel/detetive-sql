package br.com.detetivesql.jogador;

import java.security.SecureRandom;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.Optional;

import br.com.detetivesql.Sha256;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Os jogadores, no banco do sistema. */
@Repository
public class Jogadores {

    private static final SecureRandom sorteio = new SecureRandom();

    private final JdbcClient sistema;

    Jogadores(JdbcClient sistema) {
        this.sistema = sistema;
    }

    /**
     * Cadastra o jogador e devolve o token, que só ele recebe: o banco guarda
     * apenas o hash. Nenhum caso começa aqui: o relógio de um caso começa
     * quando a pessoa abre o caso no mapa.
     */
    public String cadastrar(String nome) {
        String token = novoToken();
        sistema.sql("INSERT INTO jogadores (nome, token_hash) VALUES (?, ?)").params(nome, Sha256.hex(token)).update();
        return token;
    }

    /** O jogador do token, com a tentativa que ele está jogando agora. */
    public Optional<Jogador> doToken(String token) {
        return sistema.sql("""
                        SELECT j.id, j.nome, t.caso, t.numero, t.treino, t.comecou_em, t.terminou_em,
                               (SELECT count(*) FROM tentativas o
                                WHERE o.jogador_id = j.id AND o.caso = t.caso AND NOT o.treino
                                  AND o.numero <= t.numero) AS no_caso
                        FROM jogadores j
                        LEFT JOIN tentativas t ON t.jogador_id = j.id AND t.numero = j.tentativa_atual
                        WHERE j.token_hash = ?
                        """)
                .params(Sha256.hex(token))
                .query((linha, numero) -> new Jogador(linha.getLong("id"), linha.getString("nome"), linha.getInt("caso"),
                        linha.getInt("numero"), linha.getInt("no_caso"), linha.getBoolean("treino"),
                        instante(linha, "comecou_em"), instante(linha, "terminou_em")))
                .optional();
    }

    /** 32 bytes sorteados com SecureRandom: impossível de adivinhar. */
    private static String novoToken() {
        byte[] bytes = new byte[32];
        sorteio.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static Instant instante(ResultSet linha, String coluna) throws SQLException {
        OffsetDateTime quando = linha.getObject(coluna, OffsetDateTime.class);
        return quando == null ? null : quando.toInstant();
    }
}
