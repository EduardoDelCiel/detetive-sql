package br.com.detetivesql.ranking;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import br.com.detetivesql.jogador.Jogador;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * O placar de cada tentativa e o ranking, calculados no banco do sistema.
 *
 * <p>O placar de uma tentativa tem o tempo real, as consultas, as dicas, as
 * respostas erradas, o tempo do ranking (o tempo real mais o que as dicas e os
 * erros somam) e as estrelas: uma por resolver o caso, uma por resolver sem
 * abrir a dica que mostra a resposta e uma por resolver sem errar nenhuma
 * resposta.
 *
 * <p>No ranking entra a melhor tentativa de cada jogador que já resolveu o caso.
 * Fica na frente quem tem o menor tempo no ranking; no empate, quem executou
 * menos consultas; depois, quem terminou primeiro.
 */
@Repository
public class Ranking {

    /**
     * O placar das tentativas que passam no filtro (o %s). Os parâmetros são as
     * regras do tempo, em segundos. A dica que mostra a resposta é a última de
     * cada fase. Só contam as consultas feitas durante a investigação: as feitas
     * depois de resolver o caso ficam sem fase e não mudam o placar.
     */
    private static final String PLACAR = """
            WITH placar AS (
                SELECT t.jogador_id, j.nome, t.numero AS tentativa, t.terminou_em,
                       floor(extract(epoch FROM coalesce(t.terminou_em, now()) - t.comecou_em))::bigint AS segundos_reais,
                       (SELECT count(*) FROM consultas c
                        WHERE c.jogador_id = t.jogador_id AND c.tentativa = t.numero
                          AND c.fase IS NOT NULL) AS consultas,
                       (SELECT count(*) FROM dicas_abertas d
                        WHERE d.jogador_id = t.jogador_id AND d.tentativa = t.numero) AS dicas,
                       (SELECT count(*) FROM dicas_abertas d
                        WHERE d.jogador_id = t.jogador_id AND d.tentativa = t.numero
                          AND d.numero = (SELECT max(u.numero) FROM dicas u WHERE u.fase = d.fase)) AS dicas_da_resposta,
                       (SELECT count(*) FROM respostas r
                        WHERE r.jogador_id = t.jogador_id AND r.tentativa = t.numero AND NOT r.acertou) AS erros
                FROM tentativas t JOIN jogadores j ON j.id = t.jogador_id
                WHERE %s
            ), com_tempo_do_ranking AS (
                SELECT p.*,
                       p.segundos_reais
                       + :porDica * (p.dicas - p.dicas_da_resposta)
                       + :pelaResposta * p.dicas_da_resposta
                       + :porErro * p.erros AS segundos,
                       1 + CASE WHEN p.dicas_da_resposta = 0 THEN 1 ELSE 0 END
                         + CASE WHEN p.erros = 0 THEN 1 ELSE 0 END AS estrelas
                FROM placar p
            )
            """;

    /** A melhor tentativa de cada jogador que já resolveu o caso, com a posição de cada um. */
    private static final String CLASSIFICACAO = PLACAR.formatted("t.terminou_em IS NOT NULL") + """
            , melhor_de_cada_um AS (
                SELECT DISTINCT ON (jogador_id) * FROM com_tempo_do_ranking
                ORDER BY jogador_id, segundos, consultas, terminou_em, tentativa
            )
            SELECT row_number() OVER (ORDER BY segundos, consultas, terminou_em, jogador_id) AS posicao,
                   jogador_id, nome, tentativa, segundos, segundos_reais, consultas, dicas, dicas_da_resposta, erros,
                   estrelas
            FROM melhor_de_cada_um
            """;

    /** O placar de uma tentativa, terminada ou não. */
    private static final String PLACAR_DA_TENTATIVA = PLACAR.formatted("t.jogador_id = :jogador AND t.numero = :tentativa")
            + """
            SELECT segundos_reais, consultas, dicas, dicas_da_resposta, erros, segundos, estrelas
            FROM com_tempo_do_ranking
            """;

    private final JdbcClient sistema;
    private final RegrasDoRanking regras;

    Ranking(JdbcClient sistema, RegrasDoRanking regras) {
        this.sistema = sistema;
        this.regras = regras;
    }

    /** As colocações da posição de até a posição ate, em ordem. */
    List<Colocacao> entre(long de, long ate) {
        return sistema.sql("SELECT * FROM (" + CLASSIFICACAO + ") classificacao WHERE posicao BETWEEN :de AND :ate "
                        + "ORDER BY posicao")
                .params(parametros())
                .param("de", de)
                .param("ate", ate)
                .query(Colocacao.class)
                .list();
    }

    /** A colocação do jogador (a da melhor tentativa), mesmo fora da lista. Vazio se ele ainda não resolveu o caso. */
    Optional<Colocacao> de(Jogador jogador) {
        return sistema.sql("SELECT * FROM (" + CLASSIFICACAO + ") classificacao WHERE jogador_id = :jogador")
                .params(parametros())
                .param("jogador", jogador.id())
                .query(Colocacao.class)
                .optional();
    }

    /** Quantas pessoas já resolveram o caso, em qualquer tentativa. */
    long total() {
        return sistema.sql("SELECT count(DISTINCT jogador_id) FROM tentativas WHERE terminou_em IS NOT NULL")
                .query(Long.class)
                .single();
    }

    /** O placar da tentativa atual do jogador. Se ela ainda não terminou, o tempo conta até agora. */
    public Placar daTentativa(Jogador jogador) {
        return sistema.sql(PLACAR_DA_TENTATIVA)
                .params(parametros())
                .param("jogador", jogador.id())
                .param("tentativa", jogador.tentativa())
                .query(Placar.class)
                .single();
    }

    /** As regras, em segundos, para os parâmetros do placar. */
    private Map<String, Object> parametros() {
        return Map.of(
                "porDica", regras.porDica().toSeconds(),
                "pelaResposta", regras.pelaResposta().toSeconds(),
                "porErro", regras.porErro().toSeconds());
    }

    /**
     * O placar de uma tentativa. segundos é o tempo do ranking; segundosReais, o
     * tempo de investigação, sem o que as dicas e os erros somam. dicasDaResposta
     * conta as dicas que mostraram a resposta de uma fase.
     */
    public record Placar(long segundosReais, long consultas, long dicas, long dicasDaResposta, long erros,
            long segundos, int estrelas) {
    }

    /**
     * Uma linha do ranking: a melhor tentativa do jogador. tentativa diz qual
     * foi (a primeira é 1); os outros campos são os do {@link Placar} dela.
     */
    record Colocacao(long posicao, String nome, int tentativa, long segundos, long segundosReais, long consultas,
            long dicas, long dicasDaResposta, long erros, int estrelas) {
    }
}
