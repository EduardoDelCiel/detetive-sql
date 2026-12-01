package br.com.detetivesql.consulta;

import java.sql.SQLException;

import org.springframework.stereotype.Component;

/** Transforma os erros do banco em mensagens que o jogador entende. */
@Component
class TradutorDeErros {

    private final LimitesDasConsultas limites;

    TradutorDeErros(LimitesDasConsultas limites) {
        this.limites = limites;
    }

    String traduzir(SQLException erro) {
        String mensagem = erro.getMessage() == null ? "" : erro.getMessage();
        if ("57014".equals(erro.getSQLState())) {
            return "A consulta passou de " + limites.tempoLimite().toSeconds() + " segundos e foi interrompida.";
        }
        if (mensagem.contains("maxResultBuffer")) {
            return "O resultado ficou grande demais. Escolha menos colunas ou use LIMIT.";
        }
        return mensagem;
    }
}
