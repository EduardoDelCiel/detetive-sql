package br.com.detetivesql.jogador;

import java.util.regex.Pattern;

import br.com.detetivesql.api.PedidoRecusadoException;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** POST /jogadores: recebe o nome e devolve o token do jogador. */
@RestController
class JogadorController {

    /** O nome aparece no ranking: só letras, números, espaço, ponto, hífen e apóstrofo. */
    private static final Pattern NOME_VALIDO = Pattern.compile("[\\p{L}\\p{N} .'-]{1,30}");

    private final Jogadores jogadores;

    JogadorController(Jogadores jogadores) {
        this.jogadores = jogadores;
    }

    @PostMapping("/jogadores")
    @ResponseStatus(HttpStatus.CREATED)
    NovoJogador cadastrar(@RequestBody PedidoDeCadastro pedido) {
        String nome = pedido.nome() == null ? "" : pedido.nome().strip().replaceAll("\\s+", " ");
        if (!NOME_VALIDO.matcher(nome).matches()) {
            throw new PedidoRecusadoException("O nome precisa ter de 1 a 30 caracteres, só com letras, números, "
                    + "espaço, ponto, hífen ou apóstrofo.", HttpStatus.BAD_REQUEST);
        }
        return new NovoJogador(jogadores.cadastrar(nome));
    }

    record PedidoDeCadastro(String nome) {
    }

    record NovoJogador(String token) {
    }
}
