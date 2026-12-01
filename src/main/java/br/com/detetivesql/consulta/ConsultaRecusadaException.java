package br.com.detetivesql.consulta;

import br.com.detetivesql.api.PedidoRecusadoException;

import org.springframework.http.HttpStatus;

/** A consulta do jogador não pôde rodar. A mensagem é mostrada para ele. */
public class ConsultaRecusadaException extends PedidoRecusadoException {

    public ConsultaRecusadaException(String mensagem) {
        this(mensagem, HttpStatus.BAD_REQUEST);
    }

    public ConsultaRecusadaException(String mensagem, HttpStatus status) {
        super(mensagem, status);
    }
}
