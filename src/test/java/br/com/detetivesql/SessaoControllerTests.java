package br.com.detetivesql;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * As contas: criar com senha, entrar de outro aparelho e continuar de onde
 * parou, sair só daquele aparelho e o freio para quem tenta adivinhar a senha.
 */
class SessaoControllerTests extends TesteComBancoDeDados {

    @Autowired
    JdbcClient sistema;

    @Test
    void quemEntraDeOutroAparelhoContinuaDeOndeParou() {
        String noComputador = criarConta("Detetive Viajante", "lupa123");
        abrirCaso(noComputador, 1);
        responder(noComputador, "BZ-0001, BZ-0256, BZ-0315, BZ-0777");

        // no celular: o nome vale com outras maiúsculas e espaços a mais
        MvcTestResult entrada = entrar("  detetive   VIAJANTE ", "lupa123");
        assertThat(entrada).hasStatusOk().bodyJson().extractingPath("$.nome").isEqualTo("Detetive Viajante");
        String noCelular = JsonPath.read(corpo(entrada), "$.token");
        assertThat(noCelular).isNotEqualTo(noComputador);
        assertThat(faseAtual(noCelular)).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                {"numero": 2, "investigacao": {"agente": "Detetive Viajante"}}
                """);
    }

    @Test
    void nomeOuSenhaErradosDaoAMesmaMensagem() {
        criarConta("Detetive Cuidadosa", "segredo1");
        String mensagem = "Nome de detetive ou senha incorretos.";
        assertThat(entrar("Detetive Cuidadosa", "errada")).hasStatus(HttpStatus.UNAUTHORIZED)
                .bodyJson().extractingPath("$.erro").isEqualTo(mensagem);
        assertThat(entrar("Ninguém Com Esse Nome", "segredo1")).hasStatus(HttpStatus.UNAUTHORIZED)
                .bodyJson().extractingPath("$.erro").isEqualTo(mensagem);
        assertThat(entrar("", "")).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void cadaContaTemUmNomeSoDela() {
        criarConta("Nome Disputado", "primeira");
        assertThat(cadastro("nome disputado", "segunda")).hasStatus(HttpStatus.CONFLICT)
                .bodyJson().extractingPath("$.erro").asString().startsWith("Esse nome de detetive já tem dono.");
    }

    @Test
    void senhaCurtaEhRecusada() {
        assertThat(cadastro("Senha Curta", "123")).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.erro").isEqualTo("A senha precisa ter pelo menos 6 caracteres.");
    }

    @Test
    void oBancoGuardaSoOHashDaSenha() {
        criarConta("Detetive Discreto", "minhasenha");
        String hash = sistema.sql("SELECT senha_hash FROM jogadores WHERE nome = 'Detetive Discreto'")
                .query(String.class).single();
        assertThat(hash).startsWith("$2").doesNotContain("minhasenha");
    }

    @Test
    void sairDesconectaSoAqueleAparelho() {
        String computador = criarConta("Dois Aparelhos", "senha123");
        String celular = JsonPath.read(corpo(entrar("Dois Aparelhos", "senha123")), "$.token");
        assertThat(mvc.delete().uri("/sessoes").header("Authorization", "Bearer " + celular))
                .hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.get().uri("/mapa").header("Authorization", "Bearer " + celular)).hasStatus(HttpStatus.UNAUTHORIZED);
        assertThat(mvc.get().uri("/mapa").header("Authorization", "Bearer " + computador)).hasStatusOk();
    }

    @Test
    void muitasSenhasErradasFreiamAsTentativas() {
        criarConta("Alvo de Chute", "certinha");
        for (int i = 0; i < 5; i++) {
            assertThat(entrar("Alvo de Chute", "chute" + i)).hasStatus(HttpStatus.UNAUTHORIZED);
        }
        // nem a senha certa passa enquanto a janela não acabar
        assertThat(entrar("Alvo de Chute", "certinha")).hasStatus(HttpStatus.TOO_MANY_REQUESTS)
                .bodyJson().extractingPath("$.erro").asString().startsWith("Muitas senhas erradas");
    }

    @Test
    void semSenhaContinuaJogandoNesteAparelhoMasNaoEntraDeOutro() {
        String token = cadastrar("Sem Senha");
        assertThat(faseAtual(token)).hasStatusOk();
        assertThat(entrar("Sem Senha", "qualquer")).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    private String criarConta(String nome, String senha) {
        MvcTestResult resultado = cadastro(nome, senha);
        assertThat(resultado).hasStatus(HttpStatus.CREATED);
        return JsonPath.read(corpo(resultado), "$.token");
    }

    private MvcTestResult cadastro(String nome, String senha) {
        return mvc.post().uri("/jogadores").contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\": \"" + nome + "\", \"senha\": \"" + senha + "\"}").exchange();
    }

    private MvcTestResult entrar(String nome, String senha) {
        return mvc.post().uri("/sessoes").contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\": \"" + nome + "\", \"senha\": \"" + senha + "\"}").exchange();
    }

    private static String corpo(MvcTestResult resultado) {
        return new String(resultado.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
    }
}
