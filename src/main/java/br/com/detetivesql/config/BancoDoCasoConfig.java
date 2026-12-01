package br.com.detetivesql.config;

import javax.sql.DataSource;

import com.zaxxer.hikari.HikariDataSource;
import org.flywaydb.core.Flyway;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.jdbc.autoconfigure.DataSourceProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Conexões com o banco do caso.
 *
 * <p>O banco do sistema é a conexão principal e vem da configuração padrão do
 * Spring Boot ({@code spring.datasource}). As beans daqui usam
 * {@code defaultCandidate = false} para não tomar o lugar dela: só as recebe
 * quem pedir pelo nome.
 *
 * <ul>
 * <li>{@code @Qualifier("caso")}: o dono do banco, usado pelo Flyway.</li>
 * <li>{@code @Qualifier("jogador")}: o usuário somente leitura, usado só para
 * rodar o SQL do jogador.</li>
 * </ul>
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

    @Bean(defaultCandidate = false)
    @Qualifier("jogador")
    @ConfigurationProperties("detetive.jogador.datasource")
    DataSourceProperties jogadorDataSourceProperties() {
        return new DataSourceProperties();
    }

    @Bean(defaultCandidate = false)
    @Qualifier("jogador")
    @ConfigurationProperties("detetive.jogador.datasource.hikari")
    HikariDataSource jogadorDataSource(@Qualifier("jogador") DataSourceProperties properties) {
        return properties.initializeDataSourceBuilder().type(HikariDataSource.class).build();
    }

    /**
     * Na subida, cria e atualiza as tabelas e os dados do caso com as
     * migrações de src/main/resources/db/caso. Cada arquivo roda uma vez só.
     */
    @Bean(initMethod = "migrate", defaultCandidate = false)
    @Qualifier("caso")
    Flyway casoFlyway(@Qualifier("caso") DataSource dataSource) {
        return Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:db/caso")
                .load();
    }
}
