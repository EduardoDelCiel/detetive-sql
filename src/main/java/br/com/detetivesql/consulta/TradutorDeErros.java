package br.com.detetivesql.consulta;

import java.sql.SQLException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.postgresql.util.PSQLException;
import org.postgresql.util.ServerErrorMessage;

import org.springframework.stereotype.Component;

/**
 * Transforma os erros do banco em mensagens que o jogador entende, com uma
 * dica do que fazer. Erros sem tradução aparecem como o PostgreSQL escreveu.
 * O usuário do jogador recebe as mensagens do banco sempre em inglês
 * (lc_messages = 'C'), para estes padrões funcionarem.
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

    String traduzir(SQLException erro) {
        if (erro instanceof PSQLException psql && psql.getServerErrorMessage() != null) {
            return traduzir(psql.getServerErrorMessage());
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

    private String traduzir(ServerErrorMessage erro) {
        String mensagem = erro.getMessage();
        return switch (erro.getSQLState()) {
            case "57014" -> tempoEsgotado();
            case "42601" -> mensagem.contains("end of input")
                    ? "A consulta acabou antes da hora: está faltando alguma coisa no fim."
                    : "Erro de sintaxe perto de \"" + entreAspas(mensagem) + "\" (caractere " + erro.getPosition() + ").";
            case "42P01" -> "A tabela \"" + entreAspas(mensagem)
                    + "\" não existe. As tabelas do caso são pessoas, acessos, depoimentos e compras.";
            case "42703" -> colunaInexistente(mensagem, erro.getHint());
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

    private String colunaInexistente(String mensagem, String dica) {
        Matcher coluna = COLUNA_INEXISTENTE.matcher(mensagem);
        String nome = coluna.find() ? coluna.group(1) : entreAspas(mensagem);
        String sugestao = dica == null || !dica.startsWith("Perhaps you meant") ? ""
                : " Você quis dizer \"" + entreAspas(dica) + "\"?";
        return "A coluna \"" + nome + "\" não existe." + sugestao;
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
