package br.com.detetivesql.consulta;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Acha erros de digitação no SQL do jogador, como FORM no lugar de FROM, para
 * a mensagem de erro dizer "Você quis dizer FROM?".
 *
 * <p>Só sugere quando a palavra está a uma letra de distância de um único
 * comando (uma letra a mais, a menos, trocada ou duas letras invertidas). Os
 * comandos curtos (AND, ON, BY...) ficam de fora: eles se parecem com palavras
 * comuns demais.
 */
final class SugestaoDeDigitacao {

    /** Os comandos que o jogador mais digita, e que valem uma sugestão. */
    private static final List<String> COMANDOS = List.of("SELECT", "FROM", "WHERE", "GROUP", "ORDER", "HAVING", "LIMIT",
            "OFFSET", "JOIN", "INNER", "OUTER", "LEFT", "RIGHT", "DISTINCT", "BETWEEN", "LIKE", "ILIKE", "UNION",
            "EXISTS");

    /** Palavras do SQL que estão certas e nunca viram sugestão. */
    private static final Set<String> PALAVRAS_DO_SQL = Set.of("SELECT", "FROM", "WHERE", "GROUP", "ORDER", "BY",
            "HAVING", "LIMIT", "OFFSET", "JOIN", "INNER", "OUTER", "LEFT", "RIGHT", "FULL", "CROSS", "ON", "USING",
            "DISTINCT", "BETWEEN", "LIKE", "ILIKE", "UNION", "EXCEPT", "INTERSECT", "EXISTS", "AND", "OR", "NOT", "IN",
            "IS", "NULL", "AS", "ASC", "DESC", "CASE", "WHEN", "THEN", "ELSE", "END", "TRUE", "FALSE", "ALL", "ANY",
            "WITH", "CAST", "COUNT", "SUM", "AVG", "MIN", "MAX", "LOWER", "UPPER", "EXTRACT", "INTERVAL", "DATE",
            "TIME", "TIMESTAMP", "NOW", "TABLE", "VALUES", "NULLS", "FIRST", "LAST", "OVER", "PARTITION", "FILTER");

    private SugestaoDeDigitacao() {
    }

    /** O comando que a palavra quase é, como FROM para FORM. Vazio se ela não parece um comando. */
    static Optional<String> comando(String palavra) {
        String maiuscula = palavra.toUpperCase(Locale.ROOT);
        if (maiuscula.length() < 3 || PALAVRAS_DO_SQL.contains(maiuscula) || !maiuscula.matches("[A-Z]+")) {
            return Optional.empty();
        }
        List<String> parecidos = COMANDOS.stream().filter(comando -> distancia(maiuscula, comando) == 1).toList();
        return parecidos.size() == 1 ? Optional.of(parecidos.getFirst()) : Optional.empty();
    }

    /** A opção mais parecida com a palavra, com no máximo `maximo` letras de diferença. */
    static Optional<String> parecida(String palavra, Collection<String> opcoes, int maximo) {
        String minuscula = palavra.toLowerCase(Locale.ROOT);
        String melhor = null;
        int menor = maximo + 1;
        for (String opcao : opcoes) {
            int diferenca = distancia(minuscula, opcao.toLowerCase(Locale.ROOT));
            if (diferenca < menor) {
                melhor = opcao;
                menor = diferenca;
            }
        }
        return Optional.ofNullable(melhor);
    }

    /**
     * Quantas letras é preciso pôr, tirar, trocar ou inverter (duas vizinhas)
     * para uma palavra virar a outra.
     */
    static int distancia(String a, String b) {
        int[][] custo = new int[a.length() + 1][b.length() + 1];
        for (int i = 0; i <= a.length(); i++) {
            custo[i][0] = i;
        }
        for (int j = 0; j <= b.length(); j++) {
            custo[0][j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            for (int j = 1; j <= b.length(); j++) {
                int troca = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                custo[i][j] = Math.min(Math.min(custo[i - 1][j] + 1, custo[i][j - 1] + 1), custo[i - 1][j - 1] + troca);
                if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) {
                    custo[i][j] = Math.min(custo[i][j], custo[i - 2][j - 2] + 1);
                }
            }
        }
        return custo[a.length()][b.length()];
    }

    /**
     * As palavras do SQL, com a posição de cada uma (a primeira letra do SQL é
     * a posição 1, como o PostgreSQL conta). Pula textos entre aspas simples,
     * nomes entre aspas duplas, textos entre $$ e comentários.
     */
    static List<Palavra> palavras(String sql) {
        List<Palavra> palavras = new ArrayList<>();
        int i = 0;
        while (i < sql.length()) {
            char letra = sql.charAt(i);
            if (letra == '\'' || letra == '"') {
                i = fimDasAspas(sql, i, letra);
            }
            else if (sql.startsWith("--", i)) {
                int fimDaLinha = sql.indexOf('\n', i);
                i = fimDaLinha < 0 ? sql.length() : fimDaLinha + 1;
            }
            else if (sql.startsWith("/*", i)) {
                int fim = sql.indexOf("*/", i + 2);
                i = fim < 0 ? sql.length() : fim + 2;
            }
            else if (letra == '$' && sql.indexOf('$', i + 1) > i) {
                int fimDaEtiqueta = sql.indexOf('$', i + 1);
                String etiqueta = sql.substring(i, fimDaEtiqueta + 1);
                int fim = etiqueta.matches("\\$\\w*\\$") ? sql.indexOf(etiqueta, fimDaEtiqueta + 1) : -1;
                i = fim < 0 ? i + 1 : fim + etiqueta.length();
            }
            else if (Character.isLetter(letra) || letra == '_') {
                int inicio = i;
                while (i < sql.length() && (Character.isLetterOrDigit(sql.charAt(i)) || sql.charAt(i) == '_')) {
                    i++;
                }
                palavras.add(new Palavra(sql.substring(inicio, i), inicio + 1));
            }
            else {
                i++;
            }
        }
        return palavras;
    }

    /** Onde terminam as aspas que começam em inicio. Aspas dobradas ('') contam como parte do texto. */
    private static int fimDasAspas(String sql, int inicio, char aspas) {
        int i = inicio + 1;
        while (i < sql.length()) {
            if (sql.charAt(i) == aspas) {
                if (i + 1 < sql.length() && sql.charAt(i + 1) == aspas) {
                    i += 2;
                    continue;
                }
                return i + 1;
            }
            i++;
        }
        return sql.length();
    }

    /** Uma palavra do SQL e a posição da primeira letra dela (a primeira letra do SQL é 1). */
    record Palavra(String texto, int posicao) {

        boolean contem(int outraPosicao) {
            return outraPosicao >= posicao && outraPosicao < posicao + texto.length();
        }
    }
}
