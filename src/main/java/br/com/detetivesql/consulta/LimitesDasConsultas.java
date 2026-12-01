package br.com.detetivesql.consulta;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Limites do SQL do jogador, configurados em detetive.consultas no application.yml. */
@ConfigurationProperties("detetive.consultas")
public record LimitesDasConsultas(@DefaultValue("200") int maximoDeLinhas, @DefaultValue("5s") Duration tempoLimite) {
}
