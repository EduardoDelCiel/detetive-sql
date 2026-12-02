package br.com.detetivesql.fase;

import java.util.List;

/**
 * Uma fase de um caso, como está no banco do sistema. numero é único no jogo
 * todo (as dicas, o progresso e as respostas usam ele); ordem é a posição da
 * fase no caso, de 1 a 4. O hash da resposta certa fica só aqui dentro: nunca
 * vai para o jogador.
 */
public record Fase(int numero, int caso, int ordem, String titulo, String conceito, String pista, List<String> tabelas,
        String tipoResposta, boolean respostaEmLista, String respostaHash) {
}
