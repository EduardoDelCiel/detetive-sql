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
import org.springframework.transaction.annotation.Transactional;

/** Os jogadores, no banco do sistema. */
@Repository
public class Jogadores {

    private static final SecureRandom sorteio = new SecureRandom();

    private final JdbcClient sistema;

    Jogadores(JdbcClient sistema) {
        this.sistema = sistema;
    }

    /**
     * Cadastra o jogador já na primeira fase e devolve o token, que só ele
     * recebe: o banco guarda apenas o hash. O tempo da partida começa aqui.
     */
    @Transactional
    public String cadastrar(String nome) {
        String token = novoToken();
        long id = sistema.sql("INSERT INTO jogadores (nome, token_hash) VALUES (?, ?) RETURNING id")
                .params(nome, Sha256.hex(token))
                .query(Long.class)
                .single();
        sistema.sql("INSERT INTO progresso (jogador_id, fase) VALUES (?, (SELECT min(numero) FROM fases))")
                .params(id)
                .update();
        return token;
    }

    public Optional<Jogador> doToken(String token) {
        return sistema.sql("SELECT id, nome, comecou_em, terminou_em FROM jogadores WHERE token_hash = ?")
                .params(Sha256.hex(token))
                .query((linha, numero) -> new Jogador(linha.getLong("id"), linha.getString("nome"),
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
