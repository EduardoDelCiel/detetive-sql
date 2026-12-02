package br.com.detetivesql.ranking;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Como o ranking conta o tempo, configurado em detetive.ranking no
 * application.yml. O tempo do ranking é o tempo real de investigação mais o
 * que as dicas e as respostas erradas somam; tamanho é quantas colocações a
 * lista mostra.
 *
 * @param porDica quanto soma cada dica que não é a resposta (as dicas 1 a 3 de cada fase)
 * @param pelaResposta quanto soma a última dica de uma fase, que mostra a resposta
 * @param porErro quanto soma cada resposta errada
 */
@ConfigurationProperties("detetive.ranking")
public record RegrasDoRanking(
        @DefaultValue("10") int tamanho,
        @DefaultValue("1m") Duration porDica,
        @DefaultValue("5m") Duration pelaResposta,
        @DefaultValue("1m") Duration porErro) {
}
