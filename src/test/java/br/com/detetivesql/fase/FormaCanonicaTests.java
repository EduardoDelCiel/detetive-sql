package br.com.detetivesql.fase;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import br.com.detetivesql.Sha256;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * A conferência das respostas, sem banco. As fases daqui têm os mesmos hashes
 * da migração db/sistema/V2: se os testes de acerto passam, os hashes batem
 * com as respostas de docs/planejamento/02-fases.md.
 */
class FormaCanonicaTests {

    private static final Fase FASE_1 = fase("cracha", true,
            "34b172a5ec67b342f1b9322d9b5cc9869f2357fb0fd37cad0ea1d5e281402c82");
    private static final Fase FASE_2 = fase("nome", false,
            "05288a67cd66515fb5d547860ef85eac8cd7708b71102f42b83c2bbc2aad8460");
    private static final Fase FASE_3 = fase("nome", true,
            "b51b019d947e5d9b5e23c8019715801e0f3e93a81cdab38315e8d2c355fee9db");
    private static final Fase FASE_4 = fase("nome", false,
            "ff1a3856fd838ebf9833487883aff2cf38cd2cad162acc2951545602e8d0692e");

    @ParameterizedTest
    @ValueSource(strings = {
            "BZ-0001, BZ-0256, BZ-0315, BZ-0777",
            "bz-0777,bz-0315,bz-0256,bz-0001",
            "0001 ; 0256 ; 0315 ; 0777",
            "BZ0001, BZ 0256, 0315, BZ-0777.",
            "BZ-0001, BZ-0001, BZ-0256, BZ-0315, BZ-0777",
            "BZ-0001\nBZ-0256\nBZ-0315\nBZ-0777"})
    void fase1AceitaOsCrachasEmQualquerOrdemEFormato(String resposta) {
        assertThat(acertou(resposta, FASE_1)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"BZ-0001, BZ-0256, BZ-0315", "BZ-0001, BZ-0256, BZ-0315, BZ-0777, BZ-1080",
            "1, 256, 315, 777", "BZ-0190"})
    void fase1RecusaListaComCrachaFaltandoOuSobrando(String resposta) {
        assertThat(acertou(resposta, FASE_1)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Otávio Prates", "otavio prates", "  OTÁVIO   PRATES. "})
    void fase2AceitaONomeSemImportarAcentosEMaiusculas(String resposta) {
        assertThat(acertou(resposta, FASE_2)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Otávio", "BZ-0256", "Zuleide Santos"})
    void fase2RecusaNomeIncompletoOuErrado(String resposta) {
        assertThat(acertou(resposta, FASE_2)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Diego Fontes, Murilo Tavares, Renata Kobayashi",
            "renata kobayashi; diego fontes; murilo tavares"})
    void fase3AceitaOsTresNomesEmQualquerOrdem(String resposta) {
        assertThat(acertou(resposta, FASE_3)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Diego Fontes, Murilo Tavares", "Bianca Torres, Diego Fontes, Murilo Tavares, Renata Kobayashi"})
    void fase3RecusaListaIncompletaOuComNomeAMais(String resposta) {
        assertThat(acertou(resposta, FASE_3)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Murilo Tavares", "murilo tavares!"})
    void fase4AceitaOCulpado(String resposta) {
        assertThat(acertou(resposta, FASE_4)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Murilo", "Diego Fontes", "Valdemar Rocha"})
    void fase4RecusaOsOutros(String resposta) {
        assertThat(acertou(resposta, FASE_4)).isFalse();
    }

    private static boolean acertou(String resposta, Fase fase) {
        return Sha256.hex(FormaCanonica.de(resposta, fase)).equals(fase.respostaHash());
    }

    private static Fase fase(String tipoResposta, boolean emLista, String hash) {
        return new Fase(0, 1, 1, "", "", "", List.of(), tipoResposta, emLista, hash);
    }
}
