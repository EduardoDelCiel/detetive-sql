package br.com.detetivesql.fase;

import br.com.detetivesql.api.PedidoRecusadoException;
import br.com.detetivesql.jogador.Jogador;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Abre uma dica da fase atual do jogador. As dicas abrem em ordem, sem pular:
 * assim a dica 4, que é a resposta, só sai para quem já viu as outras três.
 * Pedir de novo uma dica já aberta devolve a mesma dica, sem contar outra vez.
 * O pedido que diz ser de outra fase (veja {@link Fase#exigirNaTela}) volta com
 * 409 e não abre nada.
 */
@Service
public class AberturaDeDicas {

    private final Fases fases;
    private final Dicas dicas;

    AberturaDeDicas(Fases fases, Dicas dicas) {
        this.fases = fases;
        this.dicas = dicas;
    }

    @Transactional
    public Dica abrir(Jogador jogador, Integer numero, Integer casoNaTela, Integer faseNaTela) {
        jogador.exigirCasoAberto();
        if (numero == null) {
            throw new PedidoRecusadoException("Diga qual dica quer abrir.", HttpStatus.BAD_REQUEST);
        }
        Fase fase = fases.atualDo(jogador)
                .orElseThrow(() -> new PedidoRecusadoException("Você já resolveu o caso.", HttpStatus.CONFLICT));
        fase.exigirNaTela(casoNaTela, faseNaTela, "essa dica era de outra fase e não foi aberta.");
        int total = dicas.total(fase.numero());
        if (numero < 1 || numero > total) {
            throw new PedidoRecusadoException("Cada fase tem " + total + " dicas: escolha uma de 1 a " + total + ".",
                    HttpStatus.BAD_REQUEST);
        }
        int proxima = dicas.abertas(jogador, fase.numero()).size() + 1;
        if (numero > proxima) {
            throw new PedidoRecusadoException("Abra as dicas em ordem: a próxima é a dica " + proxima + ".",
                    HttpStatus.BAD_REQUEST);
        }
        dicas.registrar(jogador, fase.numero(), numero);
        return dicas.da(fase.numero(), numero).orElseThrow();
    }
}
