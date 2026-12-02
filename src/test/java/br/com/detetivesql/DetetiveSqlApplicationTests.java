package br.com.detetivesql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.tuple;

import java.sql.DriverManager;
import java.sql.SQLException;

import br.com.detetivesql.config.VerificacaoDosBancos;
import br.com.detetivesql.config.VerificacaoDosBancos.Conexao;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.simple.JdbcClient;

class DetetiveSqlApplicationTests extends TesteComBancoDeDados {

    @Autowired
    VerificacaoDosBancos verificacao;

    @Autowired
    @Qualifier("caso")
    JdbcClient caso;

    @Autowired
    JdbcClient sistema;

    @Test
    void flywayCriaAsTabelasDoSistemaECadastraAsFases() {
        assertThat(sistema.sql("""
                        SELECT table_name FROM information_schema.tables
                        WHERE table_schema = 'public' AND table_name <> 'flyway_schema_history'
                        """)
                .query(String.class)
                .list())
                .containsExactlyInAnyOrder("fases", "jogadores", "progresso", "consultas", "respostas", "casos",
                        "dicas", "dicas_abertas", "tentativas", "sessoes");
        assertThat(sistema.sql("SELECT numero || ' - ' || titulo || ' (' || conceito || ')' FROM fases ORDER BY numero")
                .query(String.class)
                .list())
                .containsExactly(
                        "1 - A porta que lembra de tudo (WHERE)",
                        "2 - Cada um com sua versão (JOIN)",
                        "3 - A mochila verde-limão (Datas e subconsultas)",
                        "4 - Quem rondava o pato (GROUP BY)");
    }

    @Test
    void aplicacaoSobeEConsultaOsBancos() {
        assertThat(verificacao.verificar())
                .extracting(Conexao::banco, Conexao::usuario)
                .containsExactly(
                        tuple("detetive_sistema", "detetive_sistema"),
                        tuple("detetive_caso", "detetive_caso"),
                        tuple("detetive_caso", "detetive_jogador"));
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

    @Test
    void flywayCriaAsTabelasDoCasoNumBancoVazio() {
        assertThat(caso.sql("""
                        SELECT table_name FROM information_schema.tables
                        WHERE table_schema = 'public' AND table_name <> 'flyway_schema_history'
                        """)
                .query(String.class)
                .list())
                .containsExactlyInAnyOrder("pessoas", "acessos", "depoimentos", "compras");
    }

    @Test
    void flywayCarregaOsDadosDoCaso() {
        assertThat(contar("pessoas")).isBetween(70, 80);
        assertThat(contar("acessos")).isBetween(2_000, 3_000);
        assertThat(contar("compras")).isBetween(300, 500);
        assertThat(contar("depoimentos")).isBetween(30, 40);
    }

    private int contar(String tabela) {
        return caso.sql("SELECT count(*) FROM " + tabela).query(Integer.class).single();
    }
}
