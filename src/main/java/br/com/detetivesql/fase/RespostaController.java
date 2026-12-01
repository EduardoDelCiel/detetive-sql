package br.com.detetivesql.fase;

import br.com.detetivesql.fase.ConferenciaDeRespostas.Resultado;
import br.com.detetivesql.jogador.Jogador;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** POST /respostas: confere a resposta da fase atual e diz se acertou e se o caso terminou. */
@RestController
class RespostaController {

    private final ConferenciaDeRespostas conferencia;

    RespostaController(ConferenciaDeRespostas conferencia) {
        this.conferencia = conferencia;
    }

    @PostMapping("/respostas")
    Resultado responder(Jogador jogador, @RequestBody PedidoDeResposta pedido) {
        return conferencia.conferir(jogador, pedido.resposta());
    }

    record PedidoDeResposta(String resposta) {
    }
}
