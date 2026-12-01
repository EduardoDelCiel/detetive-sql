package br.com.detetivesql.jogador;

import java.time.Instant;

/** Quem está jogando: o tempo conta de comecouEm até terminouEm, que fica vazio até o fim. */
public record Jogador(long id, String nome, Instant comecouEm, Instant terminouEm) {

    public boolean terminou() {
        return terminouEm != null;
    }
}
