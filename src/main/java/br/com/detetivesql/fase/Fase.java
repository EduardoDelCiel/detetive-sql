package br.com.detetivesql.fase;

import java.util.List;

/**
 * Uma fase do caso, como está no banco do sistema. O hash da resposta certa
 * fica só aqui dentro: nunca vai para o jogador.
 */
public record Fase(int numero, String titulo, String conceito, String pista, List<String> tabelas,
        String tipoResposta, boolean respostaEmLista, String respostaHash) {
}
