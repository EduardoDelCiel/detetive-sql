package br.com.detetivesql.caso;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

import br.com.detetivesql.api.PedidoRecusadoException;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Os casos da campanha, no banco do sistema. Eles só mudam com uma migração
 * (na subida da aplicação), então são lidos uma vez e ficam na memória.
 */
@Repository
public class Casos {

    private final JdbcClient sistema;
    private volatile List<Caso> lidos;

    Casos(JdbcClient sistema) {
        this.sistema = sistema;
    }

    /** Todos os casos, em ordem. */
    public List<Caso> todos() {
        List<Caso> casos = lidos;
        if (casos == null) {
            casos = sistema.sql("SELECT * FROM casos ORDER BY numero").query(Casos::caso).list();
            lidos = casos;
        }
        return casos;
    }

    public Optional<Caso> numero(int numero) {
        return todos().stream().filter(caso -> caso.numero() == numero).findFirst();
    }

    /** O caso pelo número, ou 404 se ele não existe. */
    public Caso exigir(int numero) {
        return numero(numero)
                .orElseThrow(() -> new PedidoRecusadoException("Esse caso não existe.", HttpStatus.NOT_FOUND));
    }

    private static Caso caso(ResultSet linha, int numero) throws SQLException {
        return new Caso(linha.getInt("numero"), linha.getString("titulo"), linha.getString("lugar"),
                linha.getString("esquema"), List.of((String[]) linha.getArray("tabelas").getArray()),
                linha.getString("historia"), linha.getString("epilogo"));
    }
}
