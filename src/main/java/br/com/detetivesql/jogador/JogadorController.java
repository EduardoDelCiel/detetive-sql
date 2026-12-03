package br.com.detetivesql.jogador;

import java.util.regex.Pattern;

import br.com.detetivesql.api.PedidoRecusadoException;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * POST /jogadores: cria a conta (nome de detetive e senha) e devolve o token da
 * sessão deste aparelho. Sem senha, o jogador joga só neste aparelho, como
 * antes das contas.
 */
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
        String nome = normalizar(pedido.nome());
        if (!NOME_VALIDO.matcher(nome).matches()) {
            throw new PedidoRecusadoException("O nome precisa ter de 1 a 30 caracteres, só com letras, números, "
                    + "espaço, ponto, hífen ou apóstrofo.", HttpStatus.BAD_REQUEST);
        }
        if (pedido.senha() != null && !Jogadores.senhaServe(pedido.senha())) {
            throw new PedidoRecusadoException("A senha precisa ter pelo menos " + Jogadores.SENHA_MINIMA
                    + " caracteres.", HttpStatus.BAD_REQUEST);
        }
        return new NovoJogador(jogadores.cadastrar(nome, pedido.senha()));
    }

    /** Tira os espaços das pontas e junta os repetidos: "  Ana   Lima " vira "Ana Lima". */
    static String normalizar(String nome) {
        return nome == null ? "" : nome.strip().replaceAll("\\s+", " ");
    }

    record PedidoDeCadastro(String nome, String senha) {
    }

    record NovoJogador(String token) {
    }
}
