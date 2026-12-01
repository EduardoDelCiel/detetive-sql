package br.com.detetivesql.consulta;

import br.com.detetivesql.jogador.Jogador;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * POST /consultas: recebe o SQL do jogador (com o token no cabeçalho) e
 * devolve as colunas e as linhas, ou uma mensagem de erro.
 */
@RestController
class ConsultaController {

    private final ConsultasDoJogador consultas;

    ConsultaController(ConsultasDoJogador consultas) {
        this.consultas = consultas;
    }

    @PostMapping("/consultas")
    ResultadoDaConsulta consultar(Jogador jogador, @RequestBody PedidoDeConsulta pedido) {
        return consultas.executar(jogador, pedido.sql());
    }

    record PedidoDeConsulta(String sql) {
    }
}
