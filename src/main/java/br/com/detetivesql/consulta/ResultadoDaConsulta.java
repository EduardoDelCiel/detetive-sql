package br.com.detetivesql.consulta;

import java.util.List;

/** O que o jogador vê depois de rodar uma consulta: o nome das colunas e as linhas. */
public record ResultadoDaConsulta(List<String> colunas, List<List<Object>> linhas) {
}
