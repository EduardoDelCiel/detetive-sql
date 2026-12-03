package br.com.detetivesql.jogador;

import java.time.Instant;

import br.com.detetivesql.api.PedidoRecusadoException;

import org.springframework.http.HttpStatus;

/**
 * Quem está jogando e a tentativa que ele joga agora: a do caso que abriu no
 * mapa, ou o treino de uma fase. tentativa é o número da tentativa no jogo
 * todo (0 enquanto a pessoa não abriu nenhum caso); tentativaNoCaso diz qual é
 * ela entre as do caso (a primeira é 1). O relógio conta de comecouEm até
 * terminouEm, que fica vazio até o fim.
 */
public record Jogador(long id, String nome, int caso, int tentativa, int tentativaNoCaso, boolean treino,
        Instant comecouEm, Instant terminouEm) {

    /** Se a tentativa atual já acabou: o caso foi resolvido ou, no treino, a fase. */
    public boolean terminou() {
        return terminouEm != null;
    }

    /** Se a pessoa já abriu algum caso no mapa. */
    public boolean investigando() {
        return tentativa > 0;
    }

    /** Para os pedidos que precisam de um caso aberto: sem caso, 409 com a explicação. */
    public Jogador exigirCasoAberto() {
        if (!investigando()) {
            throw new PedidoRecusadoException("Escolha um caso no mapa para começar a investigar.", HttpStatus.CONFLICT);
        }
        return this;
    }
}
