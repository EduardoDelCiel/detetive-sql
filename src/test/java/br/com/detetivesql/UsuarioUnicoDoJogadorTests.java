package br.com.detetivesql;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import org.springframework.http.HttpStatus;
import org.springframework.test.context.TestPropertySource;

/**
 * O jeito de antes, que continua sendo o padrão no computador com o Docker:
 * todas as conexões do SQL do jogador entram como detetive_jogador, e é o
 * próprio banco (01-criar-bancos.sh, com o superusuário) que impede um jogador
 * de ver ou derrubar a consulta do outro.
 */
@TestPropertySource(properties = "detetive.jogador.usuarios=1")
class UsuarioUnicoDoJogadorTests extends TesteComBancoDeDados {

    @Test
    void todasAsConsultasEntramComoDetetiveJogador() {
        for (int vez = 0; vez < 6; vez++) {      // mais vezes que o número de conexões do jogador
            assertThat(consultar("SELECT current_user"))
                    .hasStatusOk().bodyJson().extractingPath("$.linhas[0][0]").isEqualTo("detetive_jogador");
        }
    }

    @Test
    void oBancoImpedeDerrubarOuVerAConsultaDoOutro() {
        assertThat(consultar("SELECT pg_terminate_backend(pid) FROM pg_stat_activity WHERE pid <> pg_backend_pid()"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.erro")
                .isEqualTo("Você não tem acesso a isso. Só as tabelas do caso podem ser consultadas.");
        consultar("SELECT 'a resposta da fase 2' AS segredo");
        assertThat(consultar("SELECT count(*) FROM pg_stat_activity "
                + "WHERE query LIKE '%resposta da fase%' AND query NOT LIKE '%pg_stat_activity%'"))
                .hasStatusOk().bodyJson().extractingPath("$.linhas[0][0]").isEqualTo(0);
    }
}
