package br.com.detetivesql.jogador;

import java.nio.charset.StandardCharsets;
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
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Os jogadores e as contas, no banco do sistema.
 *
 * <p>Quem cria a conta com senha entra de qualquer aparelho: cada entrada cria
 * uma sessão, com um token só daquele aparelho. O banco guarda o hash do token
 * e a senha em BCrypt, que não dá para desfazer.
 */
@Repository
public class Jogadores {

    /** A senha vai de 6 a 72 bytes (72 é o máximo que o BCrypt usa). */
    public static final int SENHA_MINIMA = 6;
    public static final int SENHA_MAXIMA = 72;

    private static final SecureRandom sorteio = new SecureRandom();
    private static final BCryptPasswordEncoder senhas = new BCryptPasswordEncoder();
    /** Conferir um nome que não existe leva o mesmo tempo de conferir um que existe. */
    private static final String HASH_DE_NINGUEM = senhas.encode("ninguém tem esta senha");

    private final JdbcClient sistema;

    Jogadores(JdbcClient sistema) {
        this.sistema = sistema;
    }

    /**
     * Cadastra o jogador e devolve o token da sessão deste aparelho, que só ele
     * recebe. Com senha, vira uma conta: o nome fica só dela, e dá para entrar
     * de outros aparelhos. Nenhum caso começa aqui: o relógio de um caso começa
     * quando a pessoa abre o caso no mapa.
     */
    @Transactional
    public String cadastrar(String nome, String senha) {
        String token = novoToken();
        long id;
        try {
            id = sistema.sql("INSERT INTO jogadores (nome, token_hash, senha_hash) VALUES (?, ?, ?) RETURNING id")
                    .params(nome, Sha256.hex(token), senha == null ? null : senhas.encode(senha))
                    .query(Long.class)
                    .single();
        }
        catch (DuplicateKeyException nomeJaTemDono) {
            throw new PedidoRecusadoException("Esse nome de detetive já tem dono. Escolha outro, ou entre com a sua "
                    + "senha em Já tenho conta.", HttpStatus.CONFLICT);
        }
        abrirSessao(id, token);
        return token;
    }

    /** Entra na conta e devolve o token de uma sessão nova, só deste aparelho. Vazio se o nome ou a senha não batem. */
    @Transactional
    public Optional<Entrada> entrar(String nome, String senha) {
        Optional<Conta> conta = sistema.sql("""
                        SELECT id, nome, senha_hash FROM jogadores WHERE lower(nome) = lower(?) AND senha_hash IS NOT NULL
                        """)
                .params(nome)
                .query((linha, numero) -> new Conta(linha.getLong("id"), linha.getString("nome"),
                        linha.getString("senha_hash")))
                .optional();
        boolean senhaConfere = senhas.matches(senha, conta.map(Conta::senhaHash).orElse(HASH_DE_NINGUEM));
        if (conta.isEmpty() || !senhaConfere) {
            return Optional.empty();
        }
        String token = novoToken();
        abrirSessao(conta.get().id(), token);
        return Optional.of(new Entrada(token, conta.get().nome()));
    }

    /** Sai da conta só neste aparelho: o token deixa de valer. */
    public void sair(String token) {
        sistema.sql("DELETE FROM sessoes WHERE token_hash = ?").params(Sha256.hex(token)).update();
    }

    /** O jogador do token, com a tentativa que ele está jogando agora. */
    public Optional<Jogador> doToken(String token) {
        return sistema.sql("""
                        SELECT j.id, j.nome, t.caso, t.numero, t.treino, t.comecou_em, t.terminou_em,
                               (SELECT count(*) FROM tentativas o
                                WHERE o.jogador_id = j.id AND o.caso = t.caso AND NOT o.treino
                                  AND o.numero <= t.numero) AS no_caso
                        FROM sessoes s
                        JOIN jogadores j ON j.id = s.jogador_id
                        LEFT JOIN tentativas t ON t.jogador_id = j.id AND t.numero = j.tentativa_atual
                        WHERE s.token_hash = ?
                        """)
                .params(Sha256.hex(token))
                .query((linha, numero) -> new Jogador(linha.getLong("id"), linha.getString("nome"), linha.getInt("caso"),
                        linha.getInt("numero"), linha.getInt("no_caso"), linha.getBoolean("treino"),
                        instante(linha, "comecou_em"), instante(linha, "terminou_em")))
                .optional();
    }

    /** Se a senha tem um tamanho que serve. */
    public static boolean senhaServe(String senha) {
        return senha != null && senha.length() >= SENHA_MINIMA
                && senha.getBytes(StandardCharsets.UTF_8).length <= SENHA_MAXIMA;
    }

    private void abrirSessao(long jogador, String token) {
        sistema.sql("INSERT INTO sessoes (token_hash, jogador_id) VALUES (?, ?)").params(Sha256.hex(token), jogador).update();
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

    private record Conta(long id, String nome, String senhaHash) {
    }

    /** Quem entrou: o token da sessão nova e o nome como está na conta. */
    public record Entrada(String token, String nome) {
    }
}
