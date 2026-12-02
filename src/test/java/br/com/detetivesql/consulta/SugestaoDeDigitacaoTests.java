package br.com.detetivesql.consulta;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Os erros de digitação que viram "Você quis dizer...?" e os que não podem virar. */
class SugestaoDeDigitacaoTests {

    @ParameterizedTest
    @CsvSource({ "FORM, FROM", "form, FROM", "SLECT, SELECT", "WHRE, WHERE", "WEHRE, WHERE", "ODER, ORDER",
            "GRUOP, GROUP", "LIMT, LIMIT", "JION, JOIN", "DISTINC, DISTINCT", "BETWEN, BETWEEN", "HAVNG, HAVING" })
    void comandoDigitadoErradoTemSugestao(String palavra, String comando) {
        assertThat(SugestaoDeDigitacao.comando(palavra)).contains(comando);
    }

    @ParameterizedTest
    @ValueSource(strings = { "FROM", "select", "nome", "local", "cracha", "pessoas", "acessos", "valor", "texto",
            "fase", "AS", "BY", "ON", "ILKE", "data_hora", "x1" })
    void palavrasCertasOuAmbiguasNaoTemSugestao(String palavra) {
        assertThat(SugestaoDeDigitacao.comando(palavra)).isEmpty();
    }

    @Test
    void tabelaParecida() {
        List<String> tabelas = List.of("pessoas", "acessos", "depoimentos", "compras");
        assertThat(SugestaoDeDigitacao.parecida("acesso", tabelas, 2)).contains("acessos");
        assertThat(SugestaoDeDigitacao.parecida("Pessoas", tabelas, 2)).contains("pessoas");
        assertThat(SugestaoDeDigitacao.parecida("suspeitos", tabelas, 2)).isEmpty();
    }

    @Test
    void distanciaContaUmaLetraOuDuasInvertidas() {
        assertThat(SugestaoDeDigitacao.distancia("FORM", "FROM")).isEqualTo(1);
        assertThat(SugestaoDeDigitacao.distancia("WHRE", "WHERE")).isEqualTo(1);
        assertThat(SugestaoDeDigitacao.distancia("SELECT", "SELECT")).isZero();
        assertThat(SugestaoDeDigitacao.distancia("abc", "xyz")).isEqualTo(3);
    }

    @Test
    void palavrasPulamTextosNomesEntreAspasEComentarios() {
        String sql = "SELECT nome -- FORM aqui é comentário\nFROM pessoas WHERE funcao = 'FORM' AND \"FORM\" = $$FORM$$ /* FORM */";
        assertThat(SugestaoDeDigitacao.palavras(sql))
                .extracting(SugestaoDeDigitacao.Palavra::texto)
                .containsExactly("SELECT", "nome", "FROM", "pessoas", "WHERE", "funcao", "AND");
        assertThat(SugestaoDeDigitacao.palavras("SELECT nome FORM pessoas"))
                .extracting(SugestaoDeDigitacao.Palavra::posicao)
                .containsExactly(1, 8, 13, 18);
    }
}
