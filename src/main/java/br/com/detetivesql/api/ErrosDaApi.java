package br.com.detetivesql.api;

import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Todo erro da API sai no mesmo formato: {"erro": "mensagem"}. */
@RestControllerAdvice
class ErrosDaApi {

    @ExceptionHandler(PedidoRecusadoException.class)
    ResponseEntity<Erro> recusado(PedidoRecusadoException recusa) {
        return ResponseEntity.status(recusa.status()).body(new Erro(recusa.getMessage()));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<Erro> corpoInvalido() {
        return ResponseEntity.badRequest().body(new Erro("O corpo do pedido precisa ser um JSON válido."));
    }

    record Erro(String erro) {
    }
}
