package br.com.detetivesql.jogador;

import java.security.SecureRandom;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Base64;
import java.util.Optional;

import br.com.detetivesql.Sha256;
import br.com.detetivesql.api.PedidoRecusadoException;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Os jogadores e as tentativas de cada um, no banco do sistema. */
@Repository
public class Jogadores {

    private static final SecureRandom sorteio = new SecureRandom();

    private final JdbcClient sistema;

    Jogadores(JdbcClient sistema) {
        this.sistema = sistema;
    }

    /**
     * Cadastra o jogador já na primeira fase da tentativa 1 e devolve o token,
     * que só ele recebe: o banco guarda apenas o hash. O tempo da partida
     * começa aqui.
     */
    @Transactional
    public String cadastrar(String nome) {
        String token = novoToken();
        long id = sistema.sql("INSERT INTO jogadores (nome, token_hash) VALUES (?, ?) RETURNING id")
                .params(nome, Sha256.hex(token))
                .query(Long.class)
                .single();
        comecarTentativa(id, 1);
        return token;
    }

    /** O jogador do token, na tentativa mais recente. */
    public Optional<Jogador> doToken(String token) {
        return sistema.sql("""
                        SELECT j.id, j.nome, t.numero, t.comecou_em, t.terminou_em
                        FROM jogadores j JOIN tentativas t ON t.jogador_id = j.id
                        WHERE j.token_hash = ?
                        ORDER BY t.numero DESC
                        LIMIT 1
                        """)
                .params(Sha256.hex(token))
                .query((linha, numero) -> new Jogador(linha.getLong("id"), linha.getString("nome"),
                        linha.getInt("numero"), instante(linha, "comecou_em"), instante(linha, "terminou_em")))
                .optional();
    }

    /**
     * Começa uma nova tentativa, de novo na primeira fase, com o relógio, as
     * consultas, as dicas e os erros zerados. Só para quem já resolveu o caso na
     * tentativa atual. Devolve o número da nova tentativa.
     */
    @Transactional
    public int tentarDeNovo(Jogador jogador) {
        if (!jogador.terminou()) {
            throw emAndamento();
        }
        int nova = jogador.tentativa() + 1;
        try {
            comecarTentativa(jogador.id(), nova);
        }
        catch (DuplicateKeyException outroPedidoChegouAntes) {
            throw emAndamento();
        }
        return nova;
    }

    private void comecarTentativa(long jogador, int numero) {
        sistema.sql("INSERT INTO tentativas (jogador_id, numero) VALUES (?, ?)").params(jogador, numero).update();
        sistema.sql("INSERT INTO progresso (jogador_id, tentativa, fase) VALUES (?, ?, (SELECT min(numero) FROM fases))")
                .params(jogador, numero)
                .update();
    }

    private static PedidoRecusadoException emAndamento() {
        return new PedidoRecusadoException("Você já está investigando: termine esta tentativa antes de começar outra.",
                HttpStatus.CONFLICT);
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
