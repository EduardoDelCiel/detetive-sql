package br.com.detetivesql.api;

import org.springframework.http.HttpStatus;

/** Um pedido à API que não pode ser atendido. A mensagem vai para quem pediu, no campo erro. */
public class PedidoRecusadoException extends RuntimeException {

    private final HttpStatus status;

    public PedidoRecusadoException(String mensagem, HttpStatus status) {
        super(mensagem);
        this.status = status;
    }

    public HttpStatus status() {
        return status;
    }
}
