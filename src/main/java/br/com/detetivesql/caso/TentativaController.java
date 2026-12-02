package br.com.detetivesql.caso;

import br.com.detetivesql.jogador.Jogador;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * POST /tentativas: quem já resolveu o caso atual começa de novo, da fase 1,
 * para tentar um tempo melhor. O ranking fica com a melhor tentativa. Quem
 * ainda está no meio da investigação recebe 409.
 */
@RestController
class TentativaController {

    private final Investigacoes investigacoes;

    TentativaController(Investigacoes investigacoes) {
        this.investigacoes = investigacoes;
    }

    @PostMapping("/tentativas")
    @ResponseStatus(HttpStatus.CREATED)
    NovaTentativa tentarDeNovo(Jogador jogador) {
        investigacoes.tentarDeNovo(jogador);
        return new NovaTentativa(jogador.tentativaNoCaso() + 1);
    }

    /** Qual tentativa do caso começou: a segunda é 2, e assim por diante. */
    record NovaTentativa(int numero) {
    }
}
