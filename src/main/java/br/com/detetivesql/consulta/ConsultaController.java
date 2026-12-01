package br.com.detetivesql.consulta;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * POST /consultas: recebe o SQL do jogador e devolve as colunas e as linhas,
 * ou uma mensagem de erro. O token do jogador entra na etapa 5, junto com o
 * registro das consultas.
 */
@RestController
class ConsultaController {

    private final ExecutorDeConsultas executor;

    ConsultaController(ExecutorDeConsultas executor) {
        this.executor = executor;
    }

    @PostMapping("/consultas")
    ResultadoDaConsulta consultar(@RequestBody PedidoDeConsulta pedido) {
        return executor.executar(pedido.sql());
    }

    @ExceptionHandler(ConsultaRecusadaException.class)
    ResponseEntity<Erro> recusada(ConsultaRecusadaException recusa) {
        return ResponseEntity.status(recusa.status()).body(new Erro(recusa.getMessage()));
    }

    record PedidoDeConsulta(String sql) {
    }

    record Erro(String erro) {
    }
}
