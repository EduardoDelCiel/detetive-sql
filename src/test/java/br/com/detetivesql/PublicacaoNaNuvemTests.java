package br.com.detetivesql;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import br.com.detetivesql.config.BancoNaNuvem;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.testcontainers.postgresql.PostgreSQLContainer;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * O jogo inteiro num banco como o do Neon, preparado do mesmo jeito que na
 * publicação: um PostgreSQL vazio, um administrador que não é superusuário, a
 * BancoNaNuvem criando os usuários e os bancos, e a aplicação subindo com os
 * endereços que ela devolve. Sem superusuário, quem separa os jogadores é o
 * usuário por conexão.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PublicacaoNaNuvemTests {

    private static final String SEM_ACESSO = "Você não tem acesso a isso. Só as tabelas do caso podem ser consultadas.";
    private static final String SOMENTE_LEITURA = "O banco do caso é somente leitura: não dá para alterar dados.";

    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18-alpine");
    static final Map<String, String> ambiente;
    static final Map<String, String> variaveis;

    static {
        postgres.start();
        comoSuperusuario("CREATE ROLE neondb_owner LOGIN CREATEROLE CREATEDB PASSWORD 'senha-do-dono-do-neon'");
        ambiente = Map.of(
                "DATABASE_URL", "postgresql://neondb_owner:senha-do-dono-do-neon@" + postgres.getHost() + ":"
                        + postgres.getMappedPort(5432) + "/" + postgres.getDatabaseName(),
                "SISTEMA_DB_PASSWORD", "Gerada+Pelo/Render=1",
                "CASO_DB_PASSWORD", "Gerada+Pelo/Render=2",
                "JOGADOR_DB_PASSWORD", "Gerada+Pelo/Render=3");
        variaveis = BancoNaNuvem.preparar(ambiente);
    }

    /** As variáveis como o Render passa (as senhas) e as que a BancoNaNuvem devolve (os endereços). */
    @DynamicPropertySource
    static void conexoes(DynamicPropertyRegistry registry) {
        ambiente.forEach((variavel, valor) -> registry.add(variavel, () -> valor));
        variaveis.forEach((variavel, valor) -> registry.add(variavel, () -> valor));
    }

    @Autowired
    MockMvcTester mvc;

    @Test
    void oJogoFuncionaNoBancoPreparado() {
        String token = cadastrarEAbrirOCaso1("Detetive da Nuvem");
        assertThat(consultar(token, "SELECT count(*) FROM pessoas"))
                .hasStatusOk().bodyJson().extractingPath("$.linhas[0][0]").isEqualTo(74);
        assertThat(consultar(token, "SELECT current_user"))
                .hasStatusOk().bodyJson().extractingPath("$.linhas[0][0]").asString().matches("detetive_jogador_[1-8]");
        assertThat(consultar(token, "WITH apagados AS (DELETE FROM acessos RETURNING *) SELECT count(*) FROM apagados"))
                .hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.erro").isEqualTo(SOMENTE_LEITURA);
        assertThat(mvc.get().uri("/fases/atual").header("Authorization", "Bearer " + token))
                .hasStatusOk().bodyJson().extractingPath("$.caso.numero").isEqualTo(1);
    }

    @Test
    void umJogadorNaoVeNemDerrubaAConsultaDoOutro() throws Exception {
        String primeiro = cadastrarEAbrirOCaso1("Primeiro da Nuvem");
        String segundo = cadastrarEAbrirOCaso1("Segundo da Nuvem");
        CompletableFuture<MvcTestResult> demorada = CompletableFuture.supplyAsync(
                () -> consultar(primeiro, "SELECT 'segredo da nuvem' AS segredo FROM pg_sleep(2)"));
        esperarAConsultaComecar("segredo da nuvem");

        assertThat(consultar(segundo, "SELECT count(*) FROM pg_stat_activity "
                + "WHERE query LIKE '%segredo da nuvem%' AND pid <> pg_backend_pid()"))
                .hasStatusOk().bodyJson().extractingPath("$.linhas[0][0]").isEqualTo(0);
        assertThat(consultar(segundo, "SELECT pg_terminate_backend(pid) FROM pg_stat_activity "
                + "WHERE usename LIKE 'detetive_jogador%' AND pid <> pg_backend_pid()"))
                .hasStatus(HttpStatus.BAD_REQUEST).bodyJson().extractingPath("$.erro").isEqualTo(SEM_ACESSO);

        assertThat(demorada.get(10, TimeUnit.SECONDS))
                .hasStatusOk().bodyJson().extractingPath("$.linhas[0][0]").isEqualTo("segredo da nuvem");
    }

    // ------------------------------------------------------------ ajudantes

    private String cadastrarEAbrirOCaso1(String nome) {
        MvcTestResult cadastro = mvc.post().uri("/jogadores").contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\": \"" + nome + "\"}").exchange();
        String token = JsonPath.read(new String(cadastro.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8),
                "$.token");
        assertThat(mvc.post().uri("/casos/1/abrir").header("Authorization", "Bearer " + token)).hasStatusOk();
        return token;
    }

    private MvcTestResult consultar(String token, String sql) {
        return mvc.post().uri("/consultas").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"sql\": \"" + sql.replace("\"", "\\\"") + "\"}").exchange();
    }

    /** Olha como superusuário até a consulta aparecer rodando. */
    private static void esperarAConsultaComecar(String trecho) throws InterruptedException {
        for (int vez = 0; vez < 100; vez++) {
            if (comoSuperusuario("SELECT count(*) FROM pg_stat_activity WHERE state = 'active' AND query LIKE '%"
                    + trecho + "%' AND query NOT LIKE '%pg_stat_activity%'") > 0) {
                return;
            }
            Thread.sleep(20);
        }
        throw new AssertionError("A consulta demorada não começou");
    }

    private static int comoSuperusuario(String sql) {
        try (Connection conexao = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(),
                postgres.getPassword()); Statement comando = conexao.createStatement()) {
            if (!comando.execute(sql)) {
                return 0;
            }
            try (ResultSet linha = comando.getResultSet()) {
                return linha.next() ? linha.getInt(1) : 0;
            }
        }
        catch (SQLException erro) {
            throw new IllegalStateException(erro);
        }
    }
}
