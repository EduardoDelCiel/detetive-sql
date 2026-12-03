package br.com.detetivesql.fase;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Na subida da aplicação, lê o esquema das tabelas de todas as fases e deixa na
 * memória (em {@link EsquemaDoCaso}). Assim, quem abre o jogo logo depois de o
 * servidor ligar não espera a leitura do catálogo do banco.
 *
 * <p>Roda depois da conferência dos bancos. Se algo der errado aqui, o jogo
 * continua igual: o esquema só é lido na primeira vez que alguém pedir.
 */
@Component
@Order(Ordered.LOWEST_PRECEDENCE)
class EsquemaNaSubida implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(EsquemaNaSubida.class);

    private final JdbcClient sistema;
    private final EsquemaDoCaso esquema;

    EsquemaNaSubida(JdbcClient sistema, EsquemaDoCaso esquema) {
        this.sistema = sistema;
        this.esquema = esquema;
    }

    @Override
    public void run(ApplicationArguments args) {
        try {
            List<Map.Entry<String, List<String>>> tabelasDeCadaFase = sistema.sql("""
                            SELECT c.esquema, f.tabelas FROM fases f JOIN casos c ON c.numero = f.caso ORDER BY f.numero
                            """)
                    .query((linha, numero) -> Map.entry(linha.getString("esquema"),
                            List.of((String[]) linha.getArray("tabelas").getArray())))
                    .list();
            tabelasDeCadaFase.forEach(fase -> esquema.das(fase.getKey(), fase.getValue()));
            log.info("Esquema das tabelas de {} fases pronto na memória", tabelasDeCadaFase.size());
        }
        catch (RuntimeException falha) {
            log.warn("Não deu para ler o esquema das fases na subida; ele será lido no primeiro pedido", falha);
        }
    }
}
