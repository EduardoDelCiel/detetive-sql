package br.com.detetivesql.jogador;

import br.com.detetivesql.api.PedidoRecusadoException;
import br.com.detetivesql.jogador.Jogadores.Entrada;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * As sessões: entrar na conta de qualquer aparelho e sair dele.
 *
 * <ul>
 * <li>POST /sessoes: com o nome de detetive e a senha, devolve o token de uma
 * sessão nova, só deste aparelho. Nome ou senha errados: 401, com a mesma
 * mensagem para os dois (para não contar quais nomes existem). Depois de 5
 * senhas erradas em 10 minutos para o mesmo nome: 429.</li>
 * <li>DELETE /sessoes: o token deste aparelho deixa de valer.</li>
 * </ul>
 */
@RestController
class SessaoController {

    private static final String PREFIXO = "Bearer ";

    private final Jogadores jogadores;
    private final TentativasDeSenha tentativas;

    SessaoController(Jogadores jogadores, TentativasDeSenha tentativas) {
        this.jogadores = jogadores;
        this.tentativas = tentativas;
    }

    @PostMapping("/sessoes")
    Entrada entrar(@RequestBody PedidoDeEntrada pedido) {
        String nome = JogadorController.normalizar(pedido.nome());
        if (nome.isEmpty() || pedido.senha() == null || pedido.senha().isEmpty()) {
            throw new PedidoRecusadoException("Digite o nome de detetive e a senha.", HttpStatus.BAD_REQUEST);
        }
        if (!tentativas.podeTentar(nome)) {
            throw new PedidoRecusadoException("Muitas senhas erradas para esse nome. Espere alguns minutos e tente "
                    + "de novo.", HttpStatus.TOO_MANY_REQUESTS);
        }
        return jogadores.entrar(nome, pedido.senha())
                .map(entrada -> {
                    tentativas.acertou(nome);
                    return entrada;
                })
                .orElseThrow(() -> {
                    tentativas.errou(nome);
                    return new PedidoRecusadoException("Nome de detetive ou senha incorretos.", HttpStatus.UNAUTHORIZED);
                });
    }

    @DeleteMapping("/sessoes")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void sair(@RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String cabecalho) {
        if (cabecalho != null && cabecalho.startsWith(PREFIXO)) {
            jogadores.sair(cabecalho.substring(PREFIXO.length()).strip());
        }
    }

    record PedidoDeEntrada(String nome, String senha) {
    }
}
