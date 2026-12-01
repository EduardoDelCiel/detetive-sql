package br.com.detetivesql.consulta;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

/**
 * Roda o SQL do jogador no banco do caso, com o usuário somente leitura
 * detetive_jogador. Cada consulta roda numa transação que sempre é desfeita.
 */
@Service
public class ExecutorDeConsultas {

    private final DataSource jogador;

    ExecutorDeConsultas(@Qualifier("jogador") DataSource jogador) {
        this.jogador = jogador;
    }

    public ResultadoDaConsulta executar(String sql) {
        if (sql == null || sql.isBlank()) {
            throw new ConsultaRecusadaException("Escreva uma consulta SQL.");
        }
        try (Connection conexao = jogador.getConnection()) {
            conexao.setAutoCommit(false);
            try (Statement comando = conexao.createStatement()) {
                if (!comando.execute(sql)) {
                    throw new ConsultaRecusadaException("O comando rodou, mas não devolveu nenhuma tabela.");
                }
                try (ResultSet resultado = comando.getResultSet()) {
                    return ler(resultado);
                }
            }
            finally {
                conexao.rollback();     // nada do que o jogador fizer fica gravado
            }
        }
        catch (SQLException erro) {
            throw new ConsultaRecusadaException(erro.getMessage());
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
        while (resultado.next()) {
            List<Object> linha = new ArrayList<>();
            for (int coluna = 1; coluna <= quantidade; coluna++) {
                linha.add(valor(resultado, coluna, metadados.getColumnType(coluna)));
            }
            linhas.add(linha);
        }
        return new ResultadoDaConsulta(colunas, linhas);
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
