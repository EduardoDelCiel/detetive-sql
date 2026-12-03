package br.com.detetivesql.caso;

import java.util.Optional;

import br.com.detetivesql.api.PedidoRecusadoException;
import br.com.detetivesql.jogador.Jogador;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Onde as investigações começam: abrir um caso no mapa, tentar de novo um caso
 * resolvido e treinar uma fase. Cada uma dessas ações escolhe a tentativa que o
 * jogador passa a jogar (a tentativa atual), e é nela que caem as consultas, as
 * dicas e as respostas.
 *
 * <p>Os casos abrem em sequência, como num mapa de videogame: o caso 2 só abre
 * para quem resolveu o 1, o 3 para quem resolveu o 2, e assim por diante.
 *
 * <p>Os pedidos da mesma pessoa que chegam juntos (duas abas, um clique duplo)
 * passam aqui um de cada vez: cada ação trava a linha do jogador antes de olhar
 * as tentativas, e o segundo pedido já vê o que o primeiro fez.
 */
@Service
public class Investigacoes {

    private final JdbcClient sistema;
    private final Casos casos;

    Investigacoes(JdbcClient sistema, Casos casos) {
        this.sistema = sistema;
        this.casos = casos;
    }

    /**
     * Abre o caso escolhido no mapa. Quem já investigou o caso volta para a
     * última tentativa dele (em andamento, ou resolvida, para ver o resultado);
     * na primeira vez, começa uma tentativa nova, e o relógio do caso começa
     * aqui. Devolve o número da tentativa.
     */
    @Transactional
    public int abrir(Jogador jogador, int numero) {
        Caso caso = casos.exigir(numero);
        umPedidoDeCadaVez(jogador.id());
        if (!liberado(jogador.id(), caso.numero())) {
            throw new PedidoRecusadoException("Esse caso ainda está trancado: resolva o caso " + (caso.numero() - 1)
                    + " para abrir este.", HttpStatus.CONFLICT);
        }
        Optional<Integer> ultima = sistema.sql("""
                        SELECT max(numero) FROM tentativas WHERE jogador_id = ? AND caso = ? AND NOT treino
                        """)
                .params(jogador.id(), caso.numero())
                .query(Integer.class)
                .optional();
        int tentativa = ultima.isPresent() ? ultima.get() : comecar(jogador.id(), caso.numero(), primeiraFase(caso.numero()), false);
        fazerAtual(jogador.id(), tentativa);
        return tentativa;
    }

    /**
     * Começa de novo o caso atual, da fase 1, com o relógio, as consultas, as
     * dicas e os erros zerados. Só para quem já resolveu o caso. O ranking fica
     * com a melhor tentativa.
     */
    @Transactional
    public int tentarDeNovo(Jogador jogador) {
        jogador.exigirCasoAberto();
        umPedidoDeCadaVez(jogador.id());
        boolean emAndamento = sistema.sql("""
                        SELECT EXISTS (SELECT 1 FROM tentativas
                                       WHERE jogador_id = ? AND caso = ? AND NOT treino AND terminou_em IS NULL)
                        """)
                .params(jogador.id(), jogador.caso())
                .query(Boolean.class)
                .single();
        if (emAndamento) {
            throw emAndamento();
        }
        int tentativa = comecar(jogador.id(), jogador.caso(), primeiraFase(jogador.caso()), false);
        fazerAtual(jogador.id(), tentativa);
        return tentativa;
    }

    /**
     * Treino: jogar de novo uma fase que a pessoa já resolveu no caso. O treino
     * não vale no ranking e termina quando a fase é resolvida. Devolve o número
     * da tentativa de treino.
     */
    @Transactional
    public int treinar(Jogador jogador, int numero, int ordem) {
        Caso caso = casos.exigir(numero);
        umPedidoDeCadaVez(jogador.id());
        int fase = sistema.sql("SELECT numero FROM fases WHERE caso = ? AND ordem = ?")
                .params(caso.numero(), ordem)
                .query(Integer.class)
                .optional()
                .orElseThrow(() -> new PedidoRecusadoException("Essa fase não existe.", HttpStatus.NOT_FOUND));
        boolean resolvida = sistema.sql("""
                        SELECT EXISTS (SELECT 1 FROM progresso p
                                       JOIN tentativas t ON t.jogador_id = p.jogador_id AND t.numero = p.tentativa
                                       WHERE p.jogador_id = ? AND p.fase = ? AND p.concluida_em IS NOT NULL
                                         AND NOT t.treino)
                        """)
                .params(jogador.id(), fase)
                .query(Boolean.class)
                .single();
        if (!resolvida) {
            throw new PedidoRecusadoException("Você só pode treinar uma fase que já resolveu.", HttpStatus.CONFLICT);
        }
        int tentativa = comecar(jogador.id(), caso.numero(), fase, true);
        fazerAtual(jogador.id(), tentativa);
        return tentativa;
    }

    /** O caso 1 está sempre aberto; os outros, para quem resolveu o anterior. */
    boolean liberado(long jogador, int caso) {
        return caso == 1 || sistema.sql("""
                        SELECT EXISTS (SELECT 1 FROM tentativas
                                       WHERE jogador_id = ? AND caso = ? AND NOT treino AND terminou_em IS NOT NULL)
                        """)
                .params(jogador, caso - 1)
                .query(Boolean.class)
                .single();
    }

    private int primeiraFase(int caso) {
        return sistema.sql("SELECT numero FROM fases WHERE caso = ? ORDER BY ordem LIMIT 1")
                .params(caso)
                .query(Integer.class)
                .optional()
                .orElseThrow(() -> new PedidoRecusadoException("Esse caso ainda não tem fases.", HttpStatus.CONFLICT));
    }

    /** Cria a tentativa, já na fase dada, e devolve o número dela (único por jogador, no jogo todo). */
    private int comecar(long jogador, int caso, int fase, boolean treino) {
        int numero = sistema.sql("SELECT coalesce(max(numero), 0) + 1 FROM tentativas WHERE jogador_id = ?")
                .params(jogador)
                .query(Integer.class)
                .single();
        try {
            sistema.sql("INSERT INTO tentativas (jogador_id, numero, caso, treino) VALUES (?, ?, ?, ?)")
                    .params(jogador, numero, caso, treino)
                    .update();
        }
        catch (DuplicateKeyException outroPedidoChegouAntes) {
            throw emAndamento();
        }
        sistema.sql("INSERT INTO progresso (jogador_id, tentativa, fase) VALUES (?, ?, ?)")
                .params(jogador, numero, fase)
                .update();
        return numero;
    }

    /**
     * Trava a linha do jogador até o fim da transação. FOR NO KEY UPDATE não
     * barra as consultas, as dicas e as respostas, que só leem a linha (as
     * chaves estrangeiras pedem FOR KEY SHARE); barra só outro pedido daqui.
     */
    private void umPedidoDeCadaVez(long jogador) {
        sistema.sql("SELECT 1 FROM jogadores WHERE id = ? FOR NO KEY UPDATE").params(jogador).query(Integer.class).list();
    }

    private void fazerAtual(long jogador, int tentativa) {
        sistema.sql("UPDATE jogadores SET tentativa_atual = ? WHERE id = ?").params(tentativa, jogador).update();
    }

    private static PedidoRecusadoException emAndamento() {
        return new PedidoRecusadoException("Você já está investigando este caso: termine esta tentativa antes de "
                + "começar outra.", HttpStatus.CONFLICT);
    }
}
