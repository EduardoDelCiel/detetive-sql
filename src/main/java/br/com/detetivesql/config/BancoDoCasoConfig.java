package br.com.detetivesql.config;

import javax.sql.DataSource;

import com.zaxxer.hikari.HikariDataSource;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Segunda conexão da aplicação: o banco do caso.
 *
 * <p>O banco do sistema é a conexão principal e vem da configuração padrão do
 * Spring Boot ({@code spring.datasource}). As beans daqui usam
 * {@code defaultCandidate = false} para não tomar o lugar dela: só recebe o
 * banco do caso quem pedir com {@code @Qualifier("caso")}.
 */
@Configuration(proxyBeanMethods = false)
public class BancoDoCasoConfig {

    @Bean(defaultCandidate = false)
    @Qualifier("caso")
    @ConfigurationProperties("detetive.caso.datasource")
    DataSourceProperties casoDataSourceProperties() {
        return new DataSourceProperties();
    }

    @Bean(defaultCandidate = false)
    @Qualifier("caso")
    @ConfigurationProperties("detetive.caso.datasource.hikari")
    HikariDataSource casoDataSource(@Qualifier("caso") DataSourceProperties properties) {
        return properties.initializeDataSourceBuilder().type(HikariDataSource.class).build();
    }

    @Bean(defaultCandidate = false)
    @Qualifier("caso")
    JdbcClient casoJdbcClient(@Qualifier("caso") DataSource dataSource) {
        return JdbcClient.create(dataSource);
    }
}
