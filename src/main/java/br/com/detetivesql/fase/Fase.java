package br.com.detetivesql.fase;

import java.util.List;

import br.com.detetivesql.api.PedidoRecusadoException;

import org.springframework.http.HttpStatus;

/**
 * Uma fase de um caso, como está no banco do sistema. numero é único no jogo
 * todo (as dicas, o progresso e as respostas usam ele); ordem é a posição da
 * fase no caso, de 1 a 4. O hash da resposta certa fica só aqui dentro: nunca
 * vai para o jogador.
 */
public record Fase(int numero, int caso, int ordem, String titulo, String conceito, String pista, List<String> tabelas,
        String tipoResposta, boolean respostaEmLista, String respostaHash) {

    /**
     * Para os pedidos que dizem de qual fase são: caso e ordem são o que a tela
     * mostrava (o caso e o numero de GET /fases/atual). Um pedido de outra fase
     * (um clique que chega atrasado, uma aba antiga) volta com 409 e nada é
     * feito, para não contar contra a fase atual. Sem caso nem ordem, vale para
     * a fase atual, seja ela qual for.
     */
    void exigirNaTela(Integer caso, Integer ordem, String oQueNaoFoiFeito) {
        if ((caso != null && caso != this.caso) || (ordem != null && ordem != this.ordem)) {
            throw new PedidoRecusadoException("Você está na fase " + this.ordem + " do caso " + this.caso + ": "
                    + oQueNaoFoiFeito, HttpStatus.CONFLICT);
        }
    }
}
