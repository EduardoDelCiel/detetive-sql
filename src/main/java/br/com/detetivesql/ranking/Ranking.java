package br.com.detetivesql.ranking;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import br.com.detetivesql.jogador.Jogador;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * O ranking, calculado no banco do sistema. Só entra quem resolveu o caso.
 * Fica na frente quem tem o menor tempo no ranking (o tempo real mais o que as
 * dicas e as respostas erradas somam); no empate, quem executou menos
 * consultas; depois, quem terminou primeiro.
 */
@Repository
class Ranking {

    /** Todas as colocações, com a posição de cada um. Os parâmetros são as regras, em segundos. */
    private static final String CLASSIFICACAO = """
            WITH placar AS (
                SELECT j.id, j.nome, j.terminou_em,
                       floor(extract(epoch FROM j.terminou_em - j.comecou_em))::bigint AS segundos_reais,
                       (SELECT count(*) FROM consultas c WHERE c.jogador_id = j.id) AS consultas,
                       (SELECT count(*) FROM dicas_abertas d WHERE d.jogador_id = j.id) AS dicas,
                       (SELECT count(*) FROM dicas_abertas d
                        WHERE d.jogador_id = j.id
                          AND d.numero = (SELECT max(t.numero) FROM dicas t WHERE t.fase = d.fase)) AS respostas_reveladas,
                       (SELECT count(*) FROM respostas r WHERE r.jogador_id = j.id AND NOT r.acertou) AS erros
                FROM jogadores j
                WHERE j.terminou_em IS NOT NULL
            ), com_tempo_do_ranking AS (
                SELECT p.*,
                       p.segundos_reais
                       + :porDica * (p.dicas - p.respostas_reveladas)
                       + :pelaResposta * p.respostas_reveladas
                       + :porErro * p.erros AS segundos
                FROM placar p
            )
            SELECT row_number() OVER (ORDER BY segundos, consultas, terminou_em, id) AS posicao,
                   id, nome, segundos, segundos_reais, consultas, dicas, erros
            FROM com_tempo_do_ranking
            """;

    private final JdbcClient sistema;
    private final RegrasDoRanking regras;

    Ranking(JdbcClient sistema, RegrasDoRanking regras) {
        this.sistema = sistema;
        this.regras = regras;
    }

    /** As primeiras colocações, em ordem (quantas, diz detetive.ranking.tamanho). */
    List<Colocacao> primeiros() {
        return sistema.sql("SELECT * FROM (" + CLASSIFICACAO + ") classificacao ORDER BY posicao LIMIT :tamanho")
                .params(parametros())
                .param("tamanho", regras.tamanho())
                .query(Colocacao.class)
                .list();
    }

    /** A colocação do jogador, mesmo fora da lista. Vazio se ele ainda não resolveu o caso. */
    Optional<Colocacao> de(Jogador jogador) {
        return sistema.sql("SELECT * FROM (" + CLASSIFICACAO + ") classificacao WHERE id = :jogador")
                .params(parametros())
                .param("jogador", jogador.id())
                .query(Colocacao.class)
                .optional();
    }

    /** Quantas pessoas já resolveram o caso. */
    long total() {
        return sistema.sql("SELECT count(*) FROM jogadores WHERE terminou_em IS NOT NULL").query(Long.class).single();
    }

    /** As regras, em segundos, para os parâmetros da classificação. */
    private Map<String, Object> parametros() {
        return Map.of(
                "porDica", regras.porDica().toSeconds(),
                "pelaResposta", regras.pelaResposta().toSeconds(),
                "porErro", regras.porErro().toSeconds());
    }

    /**
     * Uma linha do ranking. segundos é o tempo do ranking; segundosReais, o
     * tempo de investigação, sem o que as dicas e os erros somam.
     */
    record Colocacao(long posicao, String nome, long segundos, long segundosReais, long consultas, long dicas,
            long erros) {
    }
}
