package br.com.detetivesql.api;

import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.util.ClassUtils;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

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

    /** Um valor no endereço que não serve, como /ranking?caso=abc ou /casos/um/abrir. */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<Erro> valorInvalido(MethodArgumentTypeMismatchException erro) {
        Class<?> tipo = erro.getRequiredType();
        boolean numero = tipo != null && Number.class.isAssignableFrom(ClassUtils.resolvePrimitiveIfNecessary(tipo));
        return ResponseEntity.badRequest().body(new Erro("O valor de " + erro.getName()
                + (numero ? " precisa ser um número inteiro." : " não é válido.")));
    }

    record Erro(String erro) {
    }
}
