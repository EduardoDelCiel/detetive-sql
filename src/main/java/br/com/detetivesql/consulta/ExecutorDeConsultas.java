package br.com.detetivesql.consulta;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.SQLTransientConnectionException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/**
 * Roda o SQL do jogador no banco do caso, com o usuário somente leitura
 * detetive_jogador. Cada consulta roda numa transação que sempre é desfeita,
 * com limite de tempo e de linhas.
 */
@Service
public class ExecutorDeConsultas {

    private final DataSource jogador;
    private final LimitesDasConsultas limites;
    private final ValidadorDeSql validador;
    private final TradutorDeErros tradutor;

    ExecutorDeConsultas(@Qualifier("jogador") DataSource jogador, LimitesDasConsultas limites,
            ValidadorDeSql validador, TradutorDeErros tradutor) {
        this.jogador = jogador;
        this.limites = limites;
        this.validador = validador;
        this.tradutor = tradutor;
    }

    /**
     * Roda o SQL do jogador nas tabelas do caso: esquema é o schema do caso no
     * banco do caso, e tabelas, os nomes delas (para as mensagens de erro).
     */
    public ResultadoDaConsulta executar(String sql, String esquema, List<String> tabelas) {
        String comandoDoJogador = validador.validar(sql);
        try (Connection conexao = jogador.getConnection()) {
            conexao.setAutoCommit(false);
            try (Statement comando = conexao.createStatement()) {
                // Limite no banco: o PostgreSQL interrompe a consulta depois do tempo limite
                comando.execute("SET LOCAL statement_timeout = " + limites.tempoLimite().toMillis());
                // As tabelas do caso aberto, sem precisar escrever o schema: SELECT * FROM pessoas
                comando.execute("SET LOCAL search_path TO \"" + esquema.replace("\"", "\"\"") + "\"");
                // Limite no Java: se o banco não interromper, o driver cancela um segundo depois
                comando.setQueryTimeout((int) limites.tempoLimite().toSeconds() + 1);
                // Uma linha além do limite, só para saber se o resultado foi cortado
                comando.setMaxRows(limites.maximoDeLinhas() + 1);
                if (!comando.execute(comandoDoJogador)) {
                    throw new ConsultaRecusadaException("O comando rodou, mas não devolveu nenhuma tabela.");
                }
                try (ResultSet resultado = comando.getResultSet()) {
                    return ler(resultado);
                }
            }
            finally {
                desfazer(conexao);
            }
        }
        catch (SQLTransientConnectionException todasAsConexoesOcupadas) {
            throw new ConsultaRecusadaException("O servidor está ocupado. Tente de novo em alguns segundos.",
                    HttpStatus.SERVICE_UNAVAILABLE);
        }
        catch (SQLException erro) {
            throw new ConsultaRecusadaException(tradutor.traduzir(erro, comandoDoJogador, tabelas));
        }
    }

    /**
     * Nada do que o jogador fizer fica gravado nem passa para o próximo
     * jogador que usar esta conexão. O rollback desfaz a transação e as
     * configurações mudadas com set_config, mas não solta as travas de sessão
     * (pg_advisory_lock): por isso o pg_advisory_unlock_all.
     *
     * <p>Se o driver já fechou a conexão (resultado grande demais, por exemplo),
     * não há o que desfazer: o banco descarta a transação e o pool descarta a
     * conexão. Engolir este erro deixa aparecer o erro que realmente aconteceu.
     */
    private void desfazer(Connection conexao) {
        try {
            conexao.rollback();
            try (Statement limpeza = conexao.createStatement()) {
                limpeza.execute("SELECT pg_advisory_unlock_all()");
            }
            conexao.rollback();
        }
        catch (SQLException conexaoJaFechada) {
            // o erro original segue para o jogador
        }
    }

    private ResultadoDaConsulta ler(ResultSet resultado) throws SQLException {
        ResultSetMetaData metadados = resultado.getMetaData();
        int quantidade = metadados.getColumnCount();
        List<String> colunas = new ArrayList<>();
        for (int coluna = 1; coluna <= quantidade; coluna++) {
            colunas.add(metadados.getColumnLabel(coluna));
        }
        List<List<Object>> linhas = new ArrayList<>();
        boolean cortado = false;
        while (resultado.next()) {
            if (linhas.size() == limites.maximoDeLinhas()) {
                cortado = true;
                break;
            }
            List<Object> linha = new ArrayList<>();
            for (int coluna = 1; coluna <= quantidade; coluna++) {
                linha.add(valor(resultado, coluna, metadados.getColumnType(coluna)));
            }
            linhas.add(linha);
        }
        return new ResultadoDaConsulta(colunas, linhas, cortado);
    }

    /** Números e booleanos vão como números e booleanos; o resto, como texto do PostgreSQL. */
    private Object valor(ResultSet resultado, int coluna, int tipo) throws SQLException {
        return switch (tipo) {
            case Types.SMALLINT, Types.INTEGER, Types.BIGINT, Types.NUMERIC, Types.DECIMAL,
                    Types.REAL, Types.FLOAT, Types.DOUBLE, Types.BOOLEAN, Types.BIT -> resultado.getObject(coluna);
            default -> resultado.getString(coluna);
        };
    }
}
