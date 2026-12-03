package br.com.detetivesql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

import java.sql.DriverManager;
import java.sql.SQLException;

import br.com.detetivesql.config.VerificacaoDosBancos;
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
                        "4 - Quem rondava o pato (GROUP BY)",
                        "5 - A última foto (ILIKE, ORDER BY e LIMIT)",
                        "6 - O urso na foto (JOIN com horários)",
                        "7 - A cesta de piquenique (UNION)",
                        "8 - Um voto, muitos celulares (COUNT(DISTINCT) e HAVING)",
                        "9 - O azul que não existia (EXCEPT)",
                        "10 - Uma luz no escuro (IS NULL)",
                        "11 - Os passos do fantasma (LEFT JOIN)",
                        "12 - Três pistas, um fantasma (INTERSECT)",
                        "13 - A bordo do Expresso (Mesma tabela, dois JOINs)",
                        "14 - Quem não tem álibi (NOT EXISTS)",
                        "15 - Os cartões trocados (EXISTS)",
                        "16 - A porta entre as cabines (Self join)",
                        "17 - Quem seguiu o Bento (WITH)",
                        "18 - A sala que esquentou (ROW_NUMBER)",
                        "19 - A neve não mente (LAG)",
                        "20 - O aquecedor do Observatório (Várias etapas com WITH)");
        assertThat(sistema.sql("SELECT numero || ' - ' || titulo || ' (' || esquema || ')' FROM casos ORDER BY numero")
                .query(String.class)
                .list())
                .containsExactly("1 - O sumiço do troféu (public)", "2 - Cadê o Pipoca? (parque)",
                        "3 - O Fantasma do Museu (museu)", "4 - Morte no Expresso Aurora (trem)",
                        "5 - Nevasca no Hotel Pico Gelado (hotel)");
    }

    @Test
    void aplicacaoSobeEConsultaOsBancos() {
        assertThat(verificacao.verificar())
                .extracting(conexao -> conexao.banco() + " com " + conexao.usuario())
                .satisfiesExactly(
                        sistema -> assertThat(sistema).isEqualTo("detetive_sistema com detetive_sistema"),
                        caso -> assertThat(caso).isEqualTo("detetive_caso com detetive_caso"),
                        // um dos usuários de uma conexão só (JOGADOR_DB_USUARIOS nos testes)
                        jogador -> assertThat(jogador).matches("detetive_caso com detetive_jogador_[1-8]"));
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
        // Cada caso seguinte tem o seu schema
        assertThat(caso.sql("SELECT table_name FROM information_schema.tables WHERE table_schema = 'parque'")
                .query(String.class)
                .list())
                .containsExactlyInAnyOrder("pessoas", "gatos", "posts", "escala", "catraca_norte", "catraca_sul", "votos");
        assertThat(caso.sql("SELECT table_name FROM information_schema.tables WHERE table_schema = 'museu'")
                .query(String.class)
                .list())
                .containsExactlyInAnyOrder("pessoas", "amostras", "lanternas", "sensores", "rondas", "vendas", "copistas");
        assertThat(caso.sql("SELECT table_name FROM information_schema.tables WHERE table_schema = 'trem'")
                .query(String.class)
                .list())
                .containsExactlyInAnyOrder("pessoas", "paradas", "cabines", "bilhetes", "consumos", "pedidos", "fechaduras");
        assertThat(caso.sql("SELECT table_name FROM information_schema.tables WHERE table_schema = 'hotel'")
                .query(String.class)
                .list())
                .containsExactlyInAnyOrder("pessoas", "passagens", "salas", "temperaturas", "neve", "aparelhos",
                        "conexoes");
    }

    @Test
    void flywayCarregaOsDadosDoCaso() {
        assertThat(contar("pessoas")).isBetween(70, 80);
        assertThat(contar("acessos")).isBetween(2_000, 3_000);
        assertThat(contar("compras")).isBetween(300, 500);
        assertThat(contar("depoimentos")).isBetween(30, 40);
        // Caso 2, no schema parque
        assertThat(contar("parque.pessoas")).isBetween(90, 110);
        assertThat(contar("parque.gatos")).isEqualTo(10);
        assertThat(contar("parque.posts")).isBetween(300, 400);
        assertThat(contar("parque.escala")).isBetween(30, 40);
        assertThat(contar("parque.catraca_norte") + contar("parque.catraca_sul")).isBetween(240, 300);
        assertThat(contar("parque.votos")).isBetween(60, 100);
        // Caso 3, no schema museu
        assertThat(contar("museu.pessoas")).isBetween(150, 170);
        assertThat(contar("museu.amostras")).isEqualTo(52);
        assertThat(contar("museu.lanternas")).isBetween(170, 200);
        assertThat(contar("museu.sensores")).isBetween(700, 800);
        assertThat(contar("museu.rondas")).isBetween(220, 235);
        assertThat(contar("museu.vendas")).isBetween(300, 400);
        assertThat(contar("museu.copistas")).isEqualTo(10);
        // Caso 4, no schema trem
        assertThat(contar("trem.pessoas")).isBetween(80, 90);
        assertThat(contar("trem.paradas")).isEqualTo(5);
        assertThat(contar("trem.cabines")).isEqualTo(24);
        assertThat(contar("trem.bilhetes")).isBetween(75, 85);
        assertThat(contar("trem.consumos")).isBetween(100, 130);
        assertThat(contar("trem.pedidos")).isEqualTo(15);
        assertThat(contar("trem.fechaduras")).isBetween(110, 130);
        // Caso 5, no schema hotel
        assertThat(contar("hotel.pessoas")).isEqualTo(45);
        assertThat(contar("hotel.passagens")).isBetween(70, 90);
        assertThat(contar("hotel.salas")).isEqualTo(12);
        assertThat(contar("hotel.temperaturas")).isBetween(180, 230);
        assertThat(contar("hotel.neve")).isEqualTo(85);
        assertThat(contar("hotel.aparelhos")).isBetween(65, 80);
        assertThat(contar("hotel.conexoes")).isBetween(800, 950);
    }

    private int contar(String tabela) {
        return caso.sql("SELECT count(*) FROM " + tabela).query(Integer.class).single();
    }
}
