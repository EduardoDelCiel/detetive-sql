package br.com.detetivesql.fase;

import br.com.detetivesql.Sha256;
import br.com.detetivesql.api.PedidoRecusadoException;
import br.com.detetivesql.jogador.Jogador;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Confere a resposta do jogador para a fase atual. Acerto conclui a fase e
 * libera a próxima (ou termina o caso); erro mantém a fase. Toda resposta fica
 * registrada, menos a que vem no formato errado (veja {@link FormatoDaResposta}):
 * essa volta com uma explicação e não conta como erro. A resposta que diz ser
 * de outra fase (veja {@link Fase#exigirNaTela}) volta com 409 e também não é
 * gravada.
 */
@Service
public class ConferenciaDeRespostas {

    private static final int TAMANHO_MAXIMO = 500;

    private final Fases fases;
    private final JdbcClient sistema;

    ConferenciaDeRespostas(Fases fases, JdbcClient sistema) {
        this.fases = fases;
        this.sistema = sistema;
    }

    @Transactional
    public Resultado conferir(Jogador jogador, String resposta, Integer casoNaTela, Integer faseNaTela) {
        jogador.exigirCasoAberto();
        if (resposta == null || resposta.isBlank()) {
            throw new PedidoRecusadoException("Escreva uma resposta.", HttpStatus.BAD_REQUEST);
        }
        if (resposta.length() > TAMANHO_MAXIMO) {
            throw new PedidoRecusadoException("A resposta passou de 500 caracteres.", HttpStatus.BAD_REQUEST);
        }
        Fase fase = fases.atualDo(jogador)
                .orElseThrow(() -> new PedidoRecusadoException("Você já resolveu o caso.", HttpStatus.CONFLICT));
        fase.exigirNaTela(casoNaTela, faseNaTela, "essa resposta era de outra fase e não foi conferida.");
        // formato errado não é erro: o jogador recebe a explicação, e nada é gravado nem soma tempo
        FormatoDaResposta.problema(resposta, fase).ifPresent(problema -> {
            throw new PedidoRecusadoException(problema, HttpStatus.BAD_REQUEST);
        });
        boolean acertou = Sha256.hex(FormaCanonica.de(resposta, fase)).equals(fase.respostaHash());
        sistema.sql("INSERT INTO respostas (jogador_id, tentativa, fase, resposta, acertou) VALUES (?, ?, ?, ?, ?)")
                .params(jogador.id(), jogador.tentativa(), fase.numero(), resposta, acertou)
                .update();
        boolean terminou = acertou && fases.concluir(jogador, fase);
        return new Resultado(acertou, terminou);
    }

    /** O que o jogador recebe: se acertou e se o caso terminou. */
    public record Resultado(boolean acertou, boolean terminou) {
    }
}
