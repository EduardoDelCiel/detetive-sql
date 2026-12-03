package br.com.detetivesql.fase;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Confere se a resposta tem o formato que a fase pede, antes de comparar com a
 * resposta certa. Resposta no formato errado (um nome onde a fase pede
 * crachás, um crachá onde ela pede um nome, um nome sem sobrenome ou uma lista
 * onde a resposta é uma só) não conta como erro: o jogador recebe uma
 * explicação do que a fase pede, e nada é gravado.
 *
 * <p>As pessoas do caso sempre têm nome e sobrenome. O formato aceita tudo o
 * que {@link FormaCanonica} aceita: sem acento, em minúsculas, com espaços a
 * mais e, nos crachás, sem o prefixo BZ-.
 */
final class FormatoDaResposta {

    private static final Pattern CRACHA = Pattern.compile("(?i)(bz[- ]?)?\\d{4}");
    private static final Pattern PARECE_CRACHA = Pattern.compile("(?i)(bz[- ]?)?\\d+");
    private static final Pattern PONTAS = Pattern.compile("^[\\p{Punct}\\s]+|[\\p{Punct}\\s]+$");

    private FormatoDaResposta() {
    }

    /** O que está errado no formato da resposta, para mostrar ao jogador. Vazio se o formato serve. */
    static Optional<String> problema(String resposta, Fase fase) {
        List<String> itens = Arrays.stream(resposta.split("[,;\\n]"))
                .map(item -> PONTAS.matcher(item.replaceAll("\\s+", " ")).replaceAll(""))
                .filter(item -> !item.isEmpty())
                .toList();
        boolean crachas = fase.tipoResposta().equals("cracha");
        if (!fase.respostaEmLista() && itens.size() > 1) {
            return Optional.of(switch (fase.tipoResposta()) {
                case "cracha" -> "Esta fase tem uma resposta só: mande o código de um crachá.";
                case "nome" -> "Esta fase tem uma resposta só: mande o nome de uma pessoa.";
                default -> "Esta fase tem uma resposta só.";
            });
        }
        if (fase.tipoResposta().equals("texto")) {
            return Optional.empty();
        }
        if (crachas) {
            return itens.stream().allMatch(item -> CRACHA.matcher(item).matches())
                    ? Optional.empty()
                    : Optional.of(fase.respostaEmLista()
                            ? "Esta fase pede códigos de crachá, como BZ-0123, separados por vírgula."
                            : "Esta fase pede o código de um crachá, como BZ-0123.");
        }
        if (itens.stream().anyMatch(item -> PARECE_CRACHA.matcher(item).matches())) {
            return Optional.of("Esta fase pede nomes de pessoas, não crachás. Escreva o nome completo, como aparece "
                    + "na tabela pessoas.");
        }
        if (itens.stream().anyMatch(item -> !item.matches(".*\\p{L}.*\\s+.*\\p{L}.*"))) {
            return Optional.of("Escreva o nome completo, com sobrenome, como aparece na tabela pessoas "
                    + "(por exemplo, Fulano de Tal).");
        }
        return Optional.empty();
    }
}
