package br.com.detetivesql;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;

import com.jayway.jsonpath.JsonPath;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * Base dos testes que precisam de banco: sobe um PostgreSQL temporário, com a
 * mesma imagem e o mesmo script do compose.yaml, uma vez só para todos os
 * testes. Precisa do Docker rodando. O MockMvc chama a API sem subir servidor.
 */
@SpringBootTest
@AutoConfigureMockMvc
abstract class TesteComBancoDeDados {

    static final String SENHA_SISTEMA = "senha-do-sistema";
    static final String SENHA_CASO = "senha-do-caso";
    static final String SENHA_JOGADOR = "senha-do-jogador";

    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18-alpine")
            .withEnv("SISTEMA_DB_PASSWORD", SENHA_SISTEMA)
            .withEnv("CASO_DB_PASSWORD", SENHA_CASO)
            .withEnv("JOGADOR_DB_PASSWORD", SENHA_JOGADOR)
            .withCopyFileToContainer(
                    MountableFile.forHostPath("docker/postgres/01-criar-bancos.sh", 0755),
                    "/docker-entrypoint-initdb.d/01-criar-bancos.sh");

    static {
        postgres.start();
    }

    /** As mesmas variáveis do .env, para testar também o application.yml. */
    @DynamicPropertySource
    static void conexoes(DynamicPropertyRegistry registry) {
        registry.add("SISTEMA_DB_URL", () -> url("detetive_sistema"));
        registry.add("SISTEMA_DB_PASSWORD", () -> SENHA_SISTEMA);
        registry.add("CASO_DB_URL", () -> url("detetive_caso"));
        registry.add("CASO_DB_PASSWORD", () -> SENHA_CASO);
        registry.add("JOGADOR_DB_URL", () -> url("detetive_caso"));
        registry.add("JOGADOR_DB_PASSWORD", () -> SENHA_JOGADOR);
        // Como na publicação: cada conexão do SQL do jogador com um usuário só dela
        registry.add("JOGADOR_DB_USUARIOS", () -> "8");
    }

    static String url(String banco) {
        return "jdbc:postgresql://" + postgres.getHost() + ":" + postgres.getMappedPort(5432) + "/" + banco;
    }

    @Autowired
    MockMvcTester mvc;

    private String token;

    /** O token de um jogador cadastrado só para este teste. */
    String token() {
        if (token == null) {
            token = cadastrar("Detetive de Teste");
        }
        return token;
    }

    /**
     * Cadastra um jogador pelo POST /jogadores e abre o caso 1 para ele, como a
     * tela faz quando a pessoa escolhe o caso no mapa. Devolve o token.
     */
    String cadastrar(String nome) {
        String token = cadastrarSemAbrir(nome);
        abrirCaso(token, 1);
        return token;
    }

    /** Só cadastra, sem abrir nenhum caso. */
    String cadastrarSemAbrir(String nome) {
        MvcTestResult resposta = mvc.post().uri("/jogadores")
                .contentType(MediaType.APPLICATION_JSON).content(json("nome", nome)).exchange();
        return JsonPath.read(new String(resposta.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8), "$.token");
    }

    /** POST /casos/{caso}/abrir, como o mapa faz. */
    MvcTestResult abrirCaso(String token, int caso) {
        return mvc.post().uri("/casos/" + caso + "/abrir").header("Authorization", "Bearer " + token).exchange();
    }

    /** Chama o POST /consultas como a tela vai chamar, com o jogador deste teste. */
    MvcTestResult consultar(String sql) {
        return consultar(token(), sql);
    }

    MvcTestResult consultar(String token, String sql) {
        return mvc.post().uri("/consultas").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json("sql", sql)).exchange();
    }

    MvcTestResult faseAtual(String token) {
        return mvc.get().uri("/fases/atual").header("Authorization", "Bearer " + token).exchange();
    }

    MvcTestResult responder(String token, String resposta) {
        return mvc.post().uri("/respostas").header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(json("resposta", resposta)).exchange();
    }

    /**
     * Manda o mesmo pedido de várias abas ao mesmo tempo, como duas abas abertas
     * ou um clique duplo, e devolve o status de cada resposta.
     */
    List<Integer> aoMesmoTempo(int abas, Supplier<MvcTestResult> pedido) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(abas);
        CountDownLatch largada = new CountDownLatch(1);
        try {
            List<Future<Integer>> pedidos = new ArrayList<>();
            for (int aba = 0; aba < abas; aba++) {
                pedidos.add(executor.submit(() -> {
                    largada.await();
                    return pedido.get().getResponse().getStatus();
                }));
            }
            largada.countDown();
            List<Integer> status = new ArrayList<>();
            for (Future<Integer> resposta : pedidos) {
                status.add(resposta.get(30, TimeUnit.SECONDS));
            }
            return status;
        }
        finally {
            executor.shutdownNow();
        }
    }

    static String json(String campo, String valor) {
        return "{\"" + campo + "\": \"" + valor.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\"}";
    }
}
