package br.com.detetivesql.fase;

/**
 * Uma dica da fase, de 1 (a mais fraca) a 4 (a resposta). consulta é um SQL
 * que o jogador pode colocar no terminal; vem vazia quando a dica é só texto.
 */
public record Dica(int numero, String texto, String consulta) {
}
