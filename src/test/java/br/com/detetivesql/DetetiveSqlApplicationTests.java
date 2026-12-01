package br.com.detetivesql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.tuple;

import java.sql.DriverManager;
import java.sql.SQLException;

import br.com.detetivesql.config.VerificacaoDosBancos;
import br.com.detetivesql.config.VerificacaoDosBancos.Conexao;
import org.junit.jupiter.api.Test;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

/**
 * Sobe a aplicação com um PostgreSQL temporário, criado com a mesma imagem e o
 * mesmo script do compose.yaml. Precisa do Docker rodando.
 */
@SpringBootTest
@Testcontainers
class DetetiveSqlApplicationTests {

    private static final String SENHA_SISTEMA = "senha-do-sistema";
    private static final String SENHA_CASO = "senha-do-caso";

    @Container
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18-alpine")
            .withEnv("SISTEMA_DB_PASSWORD", SENHA_SISTEMA)
            .withEnv("CASO_DB_PASSWORD", SENHA_CASO)
            .withCopyFileToContainer(
                    MountableFile.forHostPath("docker/postgres/01-criar-bancos.sh", 0755),
                    "/docker-entrypoint-initdb.d/01-criar-bancos.sh");

    /** As mesmas variáveis do .env, para testar também o application.yml. */
    @DynamicPropertySource
    static void conexoes(DynamicPropertyRegistry registry) {
        registry.add("SISTEMA_DB_URL", () -> url("detetive_sistema"));
        registry.add("SISTEMA_DB_PASSWORD", () -> SENHA_SISTEMA);
        registry.add("CASO_DB_URL", () -> url("detetive_caso"));
        registry.add("CASO_DB_PASSWORD", () -> SENHA_CASO);
    }

    private static String url(String banco) {
        return "jdbc:postgresql://" + postgres.getHost() + ":" + postgres.getMappedPort(5432) + "/" + banco;
    }

    @Autowired
    VerificacaoDosBancos verificacao;

    @Test
    void aplicacaoSobeEConsultaOsDoisBancos() {
        assertThat(verificacao.verificar())
                .extracting(Conexao::banco, Conexao::usuario)
                .containsExactly(
                        tuple("detetive_sistema", "detetive_sistema"),
                        tuple("detetive_caso", "detetive_caso"));
    }

    @Test
    void umUsuarioNaoEntraNoBancoDoOutro() {
        assertThatExceptionOfType(SQLException.class)
                .isThrownBy(() -> DriverManager.getConnection(url("detetive_sistema"), "detetive_caso", SENHA_CASO))
                .withMessageContaining("permission denied");
        assertThatExceptionOfType(SQLException.class)
                .isThrownBy(() -> DriverManager.getConnection(url("detetive_caso"), "detetive_sistema", SENHA_SISTEMA))
                .withMessageContaining("permission denied");
    }
}
