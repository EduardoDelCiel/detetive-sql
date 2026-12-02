package br.com.detetivesql.jogador;

import java.time.Instant;

/**
 * Quem está jogando, na tentativa atual: o número dela (a primeira é 1) e o
 * relógio, que conta de comecouEm até terminouEm, vazio até o fim do caso.
 */
public record Jogador(long id, String nome, int tentativa, Instant comecouEm, Instant terminouEm) {

    /** Se a tentativa atual já resolveu o caso. */
    public boolean terminou() {
        return terminouEm != null;
    }
}
