package br.com.detetivesql.jogador;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * POST /tentativas: quem já resolveu o caso começa de novo, da fase 1, para
 * tentar um tempo melhor. O ranking fica com a melhor tentativa. Quem ainda
 * está no meio da investigação recebe 409.
 */
@RestController
class TentativaController {

    private final Jogadores jogadores;

    TentativaController(Jogadores jogadores) {
        this.jogadores = jogadores;
    }

    @PostMapping("/tentativas")
    @ResponseStatus(HttpStatus.CREATED)
    NovaTentativa tentarDeNovo(Jogador jogador) {
        return new NovaTentativa(jogadores.tentarDeNovo(jogador));
    }

    /** O número da tentativa que começou: a segunda é 2, e assim por diante. */
    record NovaTentativa(int numero) {
    }
}
