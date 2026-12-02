package br.com.detetivesql.consulta;

import java.sql.Types;

import br.com.detetivesql.jogador.Jogador;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/**
 * Roda o SQL do jogador e registra a consulta no banco do sistema, tenha dado
 * certo ou não. O ranking conta essas consultas.
 */
@Service
public class ConsultasDoJogador {

    private final ExecutorDeConsultas executor;
    private final JdbcClient sistema;

    ConsultasDoJogador(ExecutorDeConsultas executor, JdbcClient sistema) {
        this.executor = executor;
        this.sistema = sistema;
    }

    public ResultadoDaConsulta executar(Jogador jogador, String sql) {
        try {
            ResultadoDaConsulta resultado = executor.executar(sql);
            registrar(jogador, sql, true, resultado.linhas().size(), null);
            return resultado;
        }
        catch (ConsultaRecusadaException recusa) {
            registrar(jogador, sql, false, null, recusa.getMessage());
            throw recusa;
        }
    }

    private void registrar(Jogador jogador, String sql, boolean deuCerto, Integer linhas, String erro) {
        String comando = sql == null ? "" : sql.substring(0, Math.min(sql.length(), ValidadorDeSql.TAMANHO_MAXIMO));
        sistema.sql("""
                        INSERT INTO consultas (jogador_id, tentativa, fase, comando, deu_certo, linhas, erro)
                        VALUES (:jogador, :tentativa,
                                (SELECT fase FROM progresso
                                 WHERE jogador_id = :jogador AND tentativa = :tentativa AND concluida_em IS NULL),
                                :comando, :deuCerto, :linhas, :erro)
                        """)
                .param("jogador", jogador.id())
                .param("tentativa", jogador.tentativa())
                .param("comando", comando)
                .param("deuCerto", deuCerto)
                .param("linhas", linhas, Types.INTEGER)
                .param("erro", erro, Types.VARCHAR)
                .update();
    }
}
