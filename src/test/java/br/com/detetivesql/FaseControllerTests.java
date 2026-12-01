package br.com.detetivesql;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/** GET /fases/atual mostra só a fase do jogador, sem a resposta. */
class FaseControllerTests extends TesteComBancoDeDados {

    @Autowired
    JdbcClient sistema;

    @Test
    void jogadorNovoVeAPistaEAsTabelasDaFase1() {
        assertThat(faseAtual(token()))
                .hasStatusOk()
                .bodyJson().isLenientlyEqualTo("""
                        {"terminou": false, "numero": 1, "titulo": "A porta que lembra de tudo", "conceito": "WHERE",
                         "tabelas": [{"nome": "acessos",
                                      "descricao": "Cada vez que um crachá encostou numa porta. Não existe registro de saída",
                                      "colunas": [{"nome": "id", "tipo": "integer"},
                                                  {"nome": "cracha", "tipo": "character varying"},
                                                  {"nome": "local", "tipo": "character varying"},
                                                  {"nome": "data_hora", "tipo": "timestamp without time zone"},
                                                  {"nome": "resultado", "tipo": "character varying",
                                                   "descricao": "liberado: a porta abriu. negado: a porta continuou trancada"}]}]}
                        """);
        assertThat(faseAtual(token()))
                .bodyJson().extractingPath("$.pista").asString().startsWith("Na ronda das 22h, o Pato de Ouro");
    }

    @Test
    void aRespostaCertaNuncaSaiDaApi() {
        assertThat(faseAtual(token())).bodyText()
                .doesNotContain("34b172a5ec67b342f1b9322d9b5cc9869f2357fb0fd37cad0ea1d5e281402c82")
                .doesNotContain("resposta");
    }

    @Test
    void cadaJogadorVeASuaPropriaFase() {
        String naFase1 = cadastrar("Novata");
        String naFase3 = cadastrar("Veterana");
        avancarAte(naFase3, 3);
        assertThat(faseAtual(naFase1)).bodyJson().extractingPath("$.numero").isEqualTo(1);
        assertThat(faseAtual(naFase3)).bodyJson().satisfies(json -> {
            assertThat(json).extractingPath("$.numero").isEqualTo(3);
            assertThat(json).extractingPath("$.tabelas[*].nome")
                    .asArray().containsExactly("acessos", "pessoas", "depoimentos", "compras");
        });
    }

    @Test
    void quemResolveuOCasoNaoTemMaisFase() {
        String campea = cadastrar("Campeã");
        sistema.sql("UPDATE progresso SET concluida_em = now() WHERE jogador_id = (SELECT id FROM jogadores WHERE token_hash = ?)")
                .params(Sha256.hex(campea)).update();
        sistema.sql("UPDATE jogadores SET terminou_em = now() WHERE token_hash = ?").params(Sha256.hex(campea)).update();
        assertThat(faseAtual(campea))
                .hasStatusOk()
                .bodyJson().isLenientlyEqualTo("{\"terminou\": true, \"numero\": null, \"tabelas\": []}");
    }

    @Test
    void semTokenNaoHaFase() {
        assertThat(mvc.get().uri("/fases/atual")).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    private MvcTestResult faseAtual(String token) {
        return mvc.get().uri("/fases/atual").header("Authorization", "Bearer " + token).exchange();
    }

    /** Simula o jogador concluindo as fases anteriores, direto no banco. */
    private void avancarAte(String token, int fase) {
        long id = sistema.sql("SELECT id FROM jogadores WHERE token_hash = ?").params(Sha256.hex(token))
                .query(Long.class).single();
        for (int anterior = 1; anterior < fase; anterior++) {
            sistema.sql("UPDATE progresso SET concluida_em = now() WHERE jogador_id = ? AND fase = ?")
                    .params(id, anterior).update();
            sistema.sql("INSERT INTO progresso (jogador_id, fase) VALUES (?, ?)").params(id, anterior + 1).update();
        }
    }
}
