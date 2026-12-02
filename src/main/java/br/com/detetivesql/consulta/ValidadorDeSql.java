package br.com.detetivesql.consulta;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

/**
 * Primeira barreira do SQL do jogador, antes de chegar ao banco: um comando
 * por vez, e só comandos de leitura.
 *
 * <p>Ela não é a proteção principal. Bloquear palavras não basta sozinho, e
 * quem garante que nada é alterado é o banco: o usuário detetive_jogador só tem
 * leitura e toda transação dele é somente leitura. Esta barreira existe para
 * dar ao jogador uma mensagem clara antes disso.
 */
@Component
class ValidadorDeSql {

    static final int TAMANHO_MAXIMO = 10_000;

    private static final Set<String> COMANDOS_DE_LEITURA = Set.of("SELECT", "WITH", "TABLE", "VALUES");
    private static final Pattern TAG_DE_DOLAR = Pattern.compile("\\$([\\p{L}_][\\p{L}\\p{N}_]*)?\\$");

    /** Confere o SQL e devolve o único comando dele, pronto para rodar. */
    String validar(String sql) {
        if (sql == null || sql.isBlank()) {
            throw new ConsultaRecusadaException("Escreva uma consulta SQL.");
        }
        if (sql.length() > TAMANHO_MAXIMO) {
            throw new ConsultaRecusadaException("A consulta passou de 10.000 caracteres.");
        }
        List<String> comandos = comandos(sql);
        if (comandos.size() > 1) {
            throw new ConsultaRecusadaException("Envie um comando por vez.");
        }
        String comando = comandos.getFirst();
        String primeira = primeiraPalavra(comando);
        if (!COMANDOS_DE_LEITURA.contains(primeira.toUpperCase(Locale.ROOT))) {
            // SLECT, SELEC...: quem digitou errado ganha a correção, e não um "só leitura"
            String sugestao = SugestaoDeDigitacao.comando(primeira)
                    .filter("SELECT"::equals)
                    .map(comandoCerto -> " Você quis dizer SELECT no lugar de \"" + primeira + "\"?")
                    .orElse("");
            throw new ConsultaRecusadaException("Só consultas de leitura são aceitas: comece com SELECT ou WITH." + sugestao);
        }
        return comando.strip();
    }

    /**
     * Separa o SQL nos ";" que não estão dentro de texto, nome entre aspas ou
     * comentário, e descarta os pedaços vazios (como o que vem depois do ";"
     * do fim).
     */
    static List<String> comandos(String sql) {
        List<String> comandos = new ArrayList<>();
        int inicio = 0;
        int i = 0;
        while (i < sql.length()) {
            char c = sql.charAt(i);
            if (sql.startsWith("--", i)) {
                i = fimDaLinha(sql, i);
            }
            else if (sql.startsWith("/*", i)) {
                i = fimDoComentario(sql, i);
            }
            else if (c == '\'') {
                i = fimDoTexto(sql, i, '\'', textoComBarraInvertida(sql, i));
            }
            else if (c == '"') {
                i = fimDoTexto(sql, i, '"', false);
            }
            else if (c == '$' && tagDeDolar(sql, i) != null) {
                String tag = tagDeDolar(sql, i);
                int fim = sql.indexOf(tag, i + tag.length());
                i = fim < 0 ? sql.length() : fim + tag.length();
            }
            else if (c == ';') {
                comandos.add(sql.substring(inicio, i));
                inicio = ++i;
            }
            else {
                i++;
            }
        }
        comandos.add(sql.substring(inicio));
        return comandos.stream().filter(comando -> pularEspacosEComentarios(comando, 0) < comando.length()).toList();
    }

    /** A primeira palavra do comando, depois de espaços, comentários e parênteses. */
    static String primeiraPalavra(String comando) {
        int i = pularEspacosEComentarios(comando, 0);
        while (i < comando.length() && comando.charAt(i) == '(') {
            i = pularEspacosEComentarios(comando, i + 1);
        }
        int inicio = i;
        while (i < comando.length() && Character.isLetter(comando.charAt(i))) {
            i++;
        }
        return comando.substring(inicio, i);
    }

    private static int pularEspacosEComentarios(String sql, int i) {
        while (i < sql.length()) {
            if (Character.isWhitespace(sql.charAt(i))) {
                i++;
            }
            else if (sql.startsWith("--", i)) {
                i = fimDaLinha(sql, i);
            }
            else if (sql.startsWith("/*", i)) {
                i = fimDoComentario(sql, i);
            }
            else {
                break;
            }
        }
        return i;
    }

    private static int fimDaLinha(String sql, int i) {
        int fim = sql.indexOf('\n', i);
        return fim < 0 ? sql.length() : fim + 1;
    }

    /** No PostgreSQL, um comentário /* pode ter outro dentro. */
    private static int fimDoComentario(String sql, int i) {
        int profundidade = 0;
        while (i < sql.length()) {
            if (sql.startsWith("/*", i)) {
                profundidade++;
                i += 2;
            }
            else if (sql.startsWith("*/", i)) {
                profundidade--;
                i += 2;
                if (profundidade == 0) {
                    return i;
                }
            }
            else {
                i++;
            }
        }
        return i;
    }

    /** Texto 'assim' ou nome "assim"; aspas dobradas ('') fazem parte do texto. */
    private static int fimDoTexto(String sql, int i, char aspas, boolean comBarraInvertida) {
        i++;
        while (i < sql.length()) {
            char c = sql.charAt(i);
            if (comBarraInvertida && c == '\\') {
                i += 2;
            }
            else if (c == aspas && i + 1 < sql.length() && sql.charAt(i + 1) == aspas) {
                i += 2;
            }
            else if (c == aspas) {
                return i + 1;
            }
            else {
                i++;
            }
        }
        return i;
    }

    /** Em E'...', a barra invertida escapa a aspa: E'it\'s'. */
    private static boolean textoComBarraInvertida(String sql, int i) {
        return i > 0 && Character.toUpperCase(sql.charAt(i - 1)) == 'E'
                && (i == 1 || !parteDeNome(sql.charAt(i - 2)));
    }

    /** $$texto$$ ou $tag$texto$tag$, desde que o $ não faça parte de um nome. */
    private static String tagDeDolar(String sql, int i) {
        if (i > 0 && parteDeNome(sql.charAt(i - 1))) {
            return null;
        }
        Matcher tag = TAG_DE_DOLAR.matcher(sql).region(i, sql.length());
        return tag.lookingAt() ? tag.group() : null;
    }

    private static boolean parteDeNome(char c) {
        return Character.isLetterOrDigit(c) || c == '_' || c == '$';
    }
}
