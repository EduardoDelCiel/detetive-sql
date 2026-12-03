package br.com.detetivesql.consulta;

import java.sql.SQLException;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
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
 * FROM), um texto entre aspas duplas, o nome de uma tabela quase certo e um
 * apelido do SELECT usado no WHERE, no HAVING ou no ON do JOIN.
 */
@Component
class TradutorDeErros {

    private static final Pattern ENTRE_ASPAS = Pattern.compile("\"([^\"]*)\"");
    private static final Pattern COLUNA_INEXISTENTE = Pattern.compile("column \"?([^\"]+?)\"? does not exist");
    private static final Pattern VALOR_INVALIDO = Pattern.compile("invalid input syntax for type ([^:]+): \"(.*)\"");
    private static final Pattern NAO_PERMITIDA_EM = Pattern.compile("functions are not allowed in (.+)");
    private static final Pattern PRECISA_DE_OVER = Pattern.compile("window function (\\w+) requires an OVER clause");
    private static final Pattern INTERVAL_SEM_ASPAS = Pattern.compile("(?i)\\bINTERVAL\\s+[0-9]");
    /** As partes da consulta que rodam antes do SELECT e por isso não enxergam os apelidos dele. */
    private static final Pattern ANTES_DO_SELECT = Pattern.compile("(?i)\\b(WHERE|HAVING|ON)\\b");
    /** As funções com OVER que não recebem coluna, como ROW_NUMBER(). */
    private static final Set<String> SEM_COLUNA = Set.of("ROW_NUMBER", "RANK", "DENSE_RANK", "PERCENT_RANK", "CUME_DIST");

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
                            + dicaDeSintaxe(sql, erro.getPosition());
            case "42P01" -> tabelaInexistente(entreAspas(mensagem), tabelas);
            case "42703" -> colunaInexistente(mensagem, erro.getHint(), sql, erro.getPosition());
            case "42702" -> "A coluna \"" + entreAspas(mensagem)
                    + "\" existe em mais de uma tabela. Diga de qual ela é, como p.id.";
            case "42803" -> erroDeAgrupamento(mensagem);
            case "42P20" -> funcaoComOverForaDoLugar(mensagem);
            case "42809" -> precisaDeOver(mensagem);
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

    /** Um comando digitado errado ou, se não for isso, o tempo do INTERVAL sem aspas: INTERVAL 30 minutes. */
    private static String dicaDeSintaxe(String sql, int posicao) {
        String comando = comandoDigitadoErrado(sql, posicao);
        if (comando.isEmpty() && INTERVAL_SEM_ASPAS.matcher(sql).find()) {
            return " O tempo do INTERVAL vai entre aspas simples: INTERVAL '30 minutes'.";
        }
        return comando;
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

    /**
     * COUNT, MAX e as outras funções que resumem várias linhas: fora do lugar,
     * uma dentro da outra ou com uma coluna que não está no GROUP BY.
     */
    private static String erroDeAgrupamento(String mensagem) {
        Matcher lugar = NAO_PERMITIDA_EM.matcher(mensagem);
        String clausula = lugar.find() ? clausula(lugar.group(1)) : null;
        if (clausula != null) {
            return "COUNT, MAX e as outras funções que resumem várias linhas não podem ficar no " + clausula
                    + ": ele olha uma linha por vez. Para filtrar grupos, use o HAVING depois do GROUP BY. "
                    + "Para comparar com um MAX, calcule o MAX antes, num WITH ou numa subconsulta.";
        }
        if (mensagem.startsWith("aggregate function calls cannot contain window function calls")) {
            return "Uma função como MAX ou COUNT não pode ter um LAG ou um ROW_NUMBER dentro. "
                    + "Calcule a função com OVER num WITH e use o MAX ou o COUNT na consulta principal.";
        }
        if (mensagem.startsWith("aggregate function calls cannot be nested")) {
            return "Uma função como COUNT ou MAX não pode ficar dentro de outra. "
                    + "Calcule a de dentro num WITH e use a de fora na consulta principal.";
        }
        return "A coluna \"" + entreAspas(mensagem) + "\" precisa estar no GROUP BY ou dentro de uma função como COUNT ou MAX.";
    }

    /**
     * ROW_NUMBER, LAG e as outras funções com OVER são calculadas depois do
     * WHERE, do GROUP BY e do HAVING. Para filtrar pelo resultado delas, o jeito
     * é calcular num WITH e filtrar na consulta principal.
     */
    private static String funcaoComOverForaDoLugar(String mensagem) {
        Matcher lugar = NAO_PERMITIDA_EM.matcher(mensagem);
        String clausula = lugar.find() ? clausula(lugar.group(1)) : null;
        if (clausula == null) {
            return "Erro do banco: " + mensagem;
        }
        return "ROW_NUMBER, LAG e as outras funções com OVER não podem ficar no " + clausula
                + ": elas são calculadas depois dele. Calcule a função num WITH, com um apelido (AS), "
                + "e filtre por esse apelido na consulta principal.";
    }

    /** Onde o PostgreSQL diz que a função não pode ficar, do jeito que o jogador escreve. Null se for outro lugar. */
    private static String clausula(String lugar) {
        return switch (lugar) {
            case "WHERE", "HAVING", "GROUP BY" -> lugar;
            case "JOIN conditions", "ON" -> "ON do JOIN";
            default -> null;
        };
    }

    /** LAG(graus) sem o OVER. */
    private static String precisaDeOver(String mensagem) {
        Matcher funcao = PRECISA_DE_OVER.matcher(mensagem);
        if (!funcao.find()) {
            return "Erro do banco: " + mensagem;
        }
        String nome = funcao.group(1).toUpperCase(Locale.ROOT);
        String exemplo = nome + (SEM_COLUNA.contains(nome) ? "()" : "(coluna)") + " OVER (ORDER BY data_hora)";
        return "O " + nome + " precisa do OVER, que diz em que ordem ler as linhas: " + exemplo + ".";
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
    private static String colunaInexistente(String mensagem, String dica, String sql, int posicao) {
        Matcher coluna = COLUNA_INEXISTENTE.matcher(mensagem);
        String nome = coluna.find() ? coluna.group(1) : entreAspas(mensagem);
        Optional<String> apelido = apelidoUsadoCedoDemais(sql, nome, posicao);
        if (apelido.isPresent()) {
            return "A coluna \"" + nome + "\" é um apelido criado com AS" + apelido.get()
                    + " Ponha a consulta num WITH e use o apelido na consulta principal, que lê o WITH no FROM.";
        }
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

    /**
     * O nome foi criado no próprio SQL com AS antes do ponto onde o banco parou
     * (posicao, a primeira letra do SQL é 1): é um apelido do SELECT, e não uma
     * coluna de tabela. Devolve o resto da explicação, com a parte da consulta
     * que não enxerga o apelido, ou vazio se não for um apelido.
     */
    private static Optional<String> apelidoUsadoCedoDemais(String sql, String nome, int posicao) {
        if (!nome.matches("[a-z_][a-z0-9_]*")) {
            return Optional.empty();
        }
        int usado = posicao > 0 ? Math.min(posicao - 1, sql.length()) : sql.length();
        Matcher apelido = Pattern
                .compile("\\bAS\\s+\"?" + Pattern.quote(nome) + "\"?(?!\\w)", Pattern.CASE_INSENSITIVE)
                .matcher(sql);
        if (!apelido.find() || apelido.end() > usado) {
            return Optional.empty();
        }
        // A última palavra WHERE, HAVING ou ON entre o apelido e o ponto onde ele foi usado
        Matcher palavra = ANTES_DO_SELECT.matcher(sql).region(apelido.end(), usado);
        String clausula = null;
        while (palavra.find()) {
            clausula = clausula(palavra.group(1).toUpperCase(Locale.ROOT));
        }
        return Optional.of(clausula == null
                ? ", e o apelido só existe no resultado do SELECT."
                : ". O " + clausula + " não enxerga os apelidos do SELECT da mesma consulta, porque roda antes dele.");
    }

    private String valorInvalido(String mensagem) {
        Matcher valor = VALOR_INVALIDO.matcher(mensagem);
        if (!valor.find()) {
            return "Valor inválido: " + mensagem + ".";
        }
        String explicacao = "O valor \"" + valor.group(2) + "\" não serve para o tipo " + valor.group(1) + ".";
        return switch (valor.group(1)) {
            // INTERVAL '30 minutos': o PostgreSQL só entende o tempo em inglês
            case "interval" -> explicacao + " Escreva o tempo em inglês, como '30 minutes', '1 hour' ou '2 days'.";
            // '23:10' sozinho: a hora precisa vir com a data
            case "timestamp" -> valor.group(2).matches("\\d{1,2}:\\d{2}(:\\d{2})?")
                    ? explicacao + " Escreva a data junto com a hora, como '2026-11-13 22:30'."
                    : explicacao;
            default -> explicacao;
        };
    }

    private static String entreAspas(String texto) {
        Matcher aspas = ENTRE_ASPAS.matcher(texto);
        return aspas.find() ? aspas.group(1) : texto;
    }
}
