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
}
