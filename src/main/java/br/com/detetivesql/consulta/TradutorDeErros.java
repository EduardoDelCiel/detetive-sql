package br.com.detetivesql.consulta;

import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;

import br.com.detetivesql.consulta.SugestaoDeDigitacao.Palavra;

import org.springframework.stereotype.Component;

/**
 * Transforma os erros do banco em mensagens que o jogador entende, com uma
 * dica do que fazer. Erros sem tradução aparecem como o PostgreSQL escreveu.
 * O usuário do jogador recebe as mensagens do banco sempre em inglês
 * (lc_messages = 'C'), para estes padrões funcionarem.
 *
 * <p>Com o SQL que o jogador mandou, a mensagem também aponta os tropeços mais
 * comuns de quem está começando: um comando digitado errado (FORM no lugar de
 * FROM), um texto entre aspas duplas e o nome de uma tabela quase certo.
 */
@Component
class TradutorDeErros {

    private static final Pattern ENTRE_ASPAS = Pattern.compile("\"([^\"]*)\"");
    private static final Pattern COLUNA_INEXISTENTE = Pattern.compile("column \"?([^\"]+?)\"? does not exist");
    private static final Pattern VALOR_INVALIDO = Pattern.compile("invalid input syntax for type ([^:]+): \"(.*)\"");

    private final LimitesDasConsultas limites;

    TradutorDeErros(LimitesDasConsultas limites) {
        this.limites = limites;
    }

    /**
     * A mensagem para o jogador. sql é o comando que ele mandou, para achar
     * erros de digitação, e tabelas são as tabelas do caso aberto.
     */
    String traduzir(SQLException erro, String sql, List<String> tabelas) {
        if (erro instanceof PSQLException psql && psql.getServerErrorMessage() != null) {
            return traduzir(psql.getServerErrorMessage(), sql == null ? "" : sql, tabelas);
        }
        // Erros do próprio driver, sem resposta do banco
        String mensagem = erro.getMessage() == null ? "" : erro.getMessage();
        if ("57014".equals(erro.getSQLState())) {
            return tempoEsgotado();
        }
        if (mensagem.contains("maxResultBuffer")) {
            return "O resultado ficou grande demais. Escolha menos colunas ou use LIMIT.";
        }
        return "Erro do banco: " + mensagem;
    }

    private String traduzir(ServerErrorMessage erro, String sql, List<String> tabelas) {
        String mensagem = erro.getMessage();
        return switch (erro.getSQLState()) {
            case "57014" -> tempoEsgotado();
            case "42601" -> mensagem.contains("end of input")
                    ? "A consulta acabou antes da hora: está faltando alguma coisa no fim."
                    : "Erro de sintaxe perto de \"" + entreAspas(mensagem) + "\" (caractere " + erro.getPosition() + ")."
                            + comandoDigitadoErrado(sql, erro.getPosition());
            case "42P01" -> tabelaInexistente(entreAspas(mensagem), tabelas);
            case "42703" -> colunaInexistente(mensagem, erro.getHint(), sql);
            case "42702" -> "A coluna \"" + entreAspas(mensagem)
                    + "\" existe em mais de uma tabela. Diga de qual ela é, como p.id.";
            case "42803" -> "A coluna \"" + entreAspas(mensagem)
                    + "\" precisa estar no GROUP BY ou dentro de uma função como COUNT ou MAX.";
            case "21000" -> "A subconsulta devolveu mais de uma linha. Troque o = por IN.";
            case "42883" -> mensagem.startsWith("operator does not exist")
                    ? "Não dá para comparar esses tipos (" + mensagem.substring(mensagem.indexOf(':') + 2)
                            + "). Confira as aspas ou converta o valor, como '2026-11-13'::date."
                    : "A função não existe ou não aceita esses tipos de valor: " + mensagem.replace("function ", "")
                            .replace(" does not exist", "") + ".";
            case "22P02", "22007" -> valorInvalido(mensagem);
            case "22008" -> "Data ou hora fora do calendário: " + mensagem + ".";
            case "22012" -> "Divisão por zero.";
            case "25006" -> "O banco do caso é somente leitura: não dá para alterar dados.";
            case "42501" -> "Você não tem acesso a isso. Só as tabelas do caso podem ser consultadas.";
            case "53100", "53200", "53400", "54000", "54001" -> "A consulta usou recursos demais. Filtre mais os dados.";
            default -> "Erro do banco: " + mensagem;
        };
    }

    private String tempoEsgotado() {
        return "A consulta passou de " + limites.tempoLimite().toSeconds() + " segundos e foi interrompida.";
    }

    /**
     * O banco parou na palavra da posição (a primeira letra do SQL é 1). O
     * comando digitado errado costuma ser essa palavra ou a anterior: em
     * "SELECT nome FORM pessoas", o banco para em pessoas, e o erro é o FORM.
     */
    private static String comandoDigitadoErrado(String sql, int posicao) {
        if (posicao <= 0) {
            return "";
        }
        List<Palavra> palavras = SugestaoDeDigitacao.palavras(sql);
        Palavra atual = null;
        Palavra anterior = null;
        for (Palavra palavra : palavras) {
            if (palavra.contem(posicao)) {
                atual = palavra;
                break;
            }
            if (palavra.posicao() > posicao) {
                break;
            }
            anterior = palavra;
        }
        for (Palavra suspeita : new Palavra[] { atual, anterior }) {
            if (suspeita == null) {
                continue;
            }
            Optional<String> comando = SugestaoDeDigitacao.comando(suspeita.texto());
            if (comando.isPresent()) {
                return " Você quis dizer " + comando.get() + " no lugar de \"" + suspeita.texto() + "\"?";
            }
        }
        return "";
    }

    private static String tabelaInexistente(String nome, List<String> tabelas) {
        String sugestao = SugestaoDeDigitacao.parecida(nome, tabelas, 2)
                .map(tabela -> " Você quis dizer " + tabela + "?")
                .orElse("");
        return "A tabela \"" + nome + "\" não existe." + sugestao + " As tabelas do caso são " + emLista(tabelas) + ".";
    }

    /** pessoas, acessos e compras. */
    private static String emLista(List<String> nomes) {
        if (nomes.size() <= 1) {
            return String.join("", nomes);
        }
        return String.join(", ", nomes.subList(0, nomes.size() - 1)) + " e " + nomes.getLast();
    }

    /**
     * Uma coluna que não existe. Quando o nome veio entre aspas duplas, ou nem
     * tem cara de coluna (espaço, acento, maiúscula), o jogador quis escrever um
     * texto: texto vai entre aspas simples.
     */
    private static String colunaInexistente(String mensagem, String dica, String sql) {
        Matcher coluna = COLUNA_INEXISTENTE.matcher(mensagem);
        String nome = coluna.find() ? coluna.group(1) : entreAspas(mensagem);
        if (dica != null && dica.startsWith("Perhaps you meant")) {
            return "A coluna \"" + nome + "\" não existe. Você quis dizer \"" + entreAspas(dica) + "\"?";
        }
        if (sql.contains("\"" + nome + "\"") || !nome.matches("[a-z_][a-z0-9_]*")) {
            return "Textos vão entre aspas simples: escreva '" + nome + "' no lugar de \"" + nome + "\". "
                    + "Com aspas duplas, o banco procura uma coluna com esse nome.";
        }
        Optional<String> comando = SugestaoDeDigitacao.comando(nome);
        if (comando.isPresent()) {
            return "A coluna \"" + nome + "\" não existe. Você quis dizer " + comando.get() + "?";
        }
        return "A coluna \"" + nome + "\" não existe. Se era um texto, escreva entre aspas simples: '" + nome + "'.";
    }

    private String valorInvalido(String mensagem) {
        Matcher valor = VALOR_INVALIDO.matcher(mensagem);
        return valor.find()
                ? "O valor \"" + valor.group(2) + "\" não serve para o tipo " + valor.group(1) + "."
                : "Valor inválido: " + mensagem + ".";
    }

    private static String entreAspas(String texto) {
        Matcher aspas = ENTRE_ASPAS.matcher(texto);
        return aspas.find() ? aspas.group(1) : texto;
    }
}
