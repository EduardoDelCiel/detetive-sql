package br.com.detetivesql.consulta;

import org.springframework.http.HttpStatus;

/** A consulta do jogador não pôde rodar. A mensagem é mostrada para ele. */
public class ConsultaRecusadaException extends RuntimeException {

    private final HttpStatus status;

    public ConsultaRecusadaException(String mensagem) {
        this(mensagem, HttpStatus.BAD_REQUEST);
    }

    public ConsultaRecusadaException(String mensagem, HttpStatus status) {
        super(mensagem);
        this.status = status;
    }

    public HttpStatus status() {
        return status;
    }
}
