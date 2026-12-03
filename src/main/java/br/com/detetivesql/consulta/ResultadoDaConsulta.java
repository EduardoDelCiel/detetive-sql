package br.com.detetivesql.consulta;

import java.util.List;

/**
 * O que o jogador vê depois de rodar uma consulta: o nome das colunas, as
 * linhas e se o resultado foi cortado no limite de linhas.
 */
public record ResultadoDaConsulta(List<String> colunas, List<List<Object>> linhas, boolean cortado) {
}
