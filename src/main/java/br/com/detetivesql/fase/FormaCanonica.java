package br.com.detetivesql.fase;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A forma canônica de uma resposta, que é comparada com o hash guardado na
 * fase (veja "Como conferir as respostas" em docs/planejamento/02-fases.md).
 *
 * <p>Não importam maiúsculas, acentos, espaços repetidos nem pontuação nas
 * pontas. Nas respostas em lista, não importam a ordem nem os repetidos. Nos
 * crachás, o prefixo BZ- é opcional.
 */
final class FormaCanonica {

    private FormaCanonica() {
    }

    static String de(String resposta, Fase fase) {
        Stream<String> itens = fase.respostaEmLista() ? Arrays.stream(resposta.split("[,;\\n]")) : Stream.of(resposta);
        return itens.map(item -> normalizar(item, fase.tipoResposta()))
                .filter(item -> !item.isEmpty())
                .distinct()
                .sorted()
                .collect(Collectors.joining(","));
    }

    private static String normalizar(String item, String tipoResposta) {
        String texto = Normalizer.normalize(item, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("\\s+", " ")
                .replaceAll("^[\\p{Punct}\\s]+|[\\p{Punct}\\s]+$", "");
        return tipoResposta.equals("cracha") ? texto.replaceFirst("^bz[- ]?", "") : texto;
    }
}
