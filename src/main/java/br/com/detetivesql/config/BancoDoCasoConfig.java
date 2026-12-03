package br.com.detetivesql.config;

import javax.sql.DataSource;

import com.zaxxer.hikari.HikariDataSource;
import org.flywaydb.core.Flyway;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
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
 * <li>{@code @Qualifier("jogador")}: o usuário somente leitura (ou os usuários,
 * um por conexão), usado só para rodar o SQL do jogador.</li>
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

    /**
     * Com detetive.jogador.usuarios = 1, todas as conexões entram como
     * detetive_jogador. Com mais, cada conexão entra com um usuário só dela
     * (veja {@link UmUsuarioPorConexao}). As regras do pool, como o tamanho e
     * o tempo de espera, são as mesmas nos dois casos.
     */
    @Bean(defaultCandidate = false)
    @Qualifier("jogador")
    @ConfigurationProperties("detetive.jogador.datasource.hikari")
    HikariDataSource jogadorDataSource(@Qualifier("jogador") DataSourceProperties properties,
            @Value("${detetive.jogador.usuarios:1}") int usuarios) {
        if (usuarios <= 1) {
            return properties.initializeDataSourceBuilder().type(HikariDataSource.class).build();
        }
        HikariDataSource pool = new HikariDataSource();
        pool.setDataSource(new UmUsuarioPorConexao(properties.determineUrl(), properties.determineUsername(),
                properties.determinePassword(), usuarios, pool::getDataSourceProperties));
        return pool;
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
