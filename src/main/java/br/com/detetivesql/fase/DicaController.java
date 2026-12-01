package br.com.detetivesql.fase;

import br.com.detetivesql.jogador.Jogador;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** POST /dicas: abre a próxima dica da fase atual, uma de cada vez. */
@RestController
class DicaController {

    private final AberturaDeDicas abertura;

    DicaController(AberturaDeDicas abertura) {
        this.abertura = abertura;
    }

    @PostMapping("/dicas")
    Dica abrir(Jogador jogador, @RequestBody PedidoDeDica pedido) {
        return abertura.abrir(jogador, pedido.numero());
    }

    record PedidoDeDica(Integer numero) {
    }
}
