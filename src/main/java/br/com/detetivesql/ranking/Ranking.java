package br.com.detetivesql.ranking;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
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
     * O tempo do ranking e as estrelas de cada linha do placar. Os parâmetros
     * são as regras do tempo, em segundos.
     */
    private static final String COM_TEMPO_DO_RANKING = """
            , com_tempo_do_ranking AS (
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

    /**
     * O placar de uma tentativa só, terminada ou não (se não terminou, o tempo
     * conta até agora). Cada número é contado direto, só para ela.
     *
     * <p>Só contam as consultas feitas durante a investigação: as feitas depois
     * de resolver o caso ficam sem fase. A dica que mostra a resposta é a
     * última de cada fase.
     */
    private static final String PLACAR_DA_TENTATIVA = """
            WITH placar AS (
                SELECT floor(extract(epoch FROM coalesce(t.terminou_em, now()) - t.comecou_em))::bigint AS segundos_reais,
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
                FROM tentativas t
                WHERE t.jogador_id = :jogador AND t.numero = :tentativa
            )
            """ + COM_TEMPO_DO_RANKING + """
            SELECT segundos_reais, consultas, dicas, dicas_da_resposta, erros, segundos, estrelas
            FROM com_tempo_do_ranking
            """;

    /**
     * A classificação: o placar de todas as tentativas terminadas, a melhor de
     * cada jogador e a posição de cada um. As consultas, as dicas e os erros
     * são contados de uma vez para todas as tentativas (GROUP BY), e não um por
     * um: com milhares de jogadores, é o que deixa o ranking rápido. As regras
     * do placar são as mesmas de PLACAR_DA_TENTATIVA.
     */
    private static final String CLASSIFICACAO = """
            WITH consultas_por_tentativa AS (
                SELECT jogador_id, tentativa, count(*) AS consultas
                FROM consultas WHERE fase IS NOT NULL
                GROUP BY jogador_id, tentativa
            ), dicas_por_tentativa AS (
                SELECT a.jogador_id, a.tentativa, count(*) AS dicas,
                       count(*) FILTER (WHERE a.numero = u.ultima) AS dicas_da_resposta
                FROM dicas_abertas a
                JOIN (SELECT fase, max(numero) AS ultima FROM dicas GROUP BY fase) u ON u.fase = a.fase
                GROUP BY a.jogador_id, a.tentativa
            ), erros_por_tentativa AS (
                SELECT jogador_id, tentativa, count(*) AS erros
                FROM respostas WHERE NOT acertou
                GROUP BY jogador_id, tentativa
            ), placar AS (
                SELECT t.jogador_id, j.nome, t.numero AS tentativa, t.terminou_em,
                       floor(extract(epoch FROM t.terminou_em - t.comecou_em))::bigint AS segundos_reais,
                       coalesce(c.consultas, 0) AS consultas,
                       coalesce(d.dicas, 0) AS dicas,
                       coalesce(d.dicas_da_resposta, 0) AS dicas_da_resposta,
                       coalesce(e.erros, 0) AS erros
                FROM tentativas t
                JOIN jogadores j ON j.id = t.jogador_id
                LEFT JOIN consultas_por_tentativa c ON c.jogador_id = t.jogador_id AND c.tentativa = t.numero
                LEFT JOIN dicas_por_tentativa d ON d.jogador_id = t.jogador_id AND d.tentativa = t.numero
                LEFT JOIN erros_por_tentativa e ON e.jogador_id = t.jogador_id AND e.tentativa = t.numero
                WHERE t.terminou_em IS NOT NULL
            )
            """ + COM_TEMPO_DO_RANKING + """
            , melhor_de_cada_um AS (
                SELECT DISTINCT ON (jogador_id) * FROM com_tempo_do_ranking
                ORDER BY jogador_id, segundos, consultas, terminou_em, tentativa
            ), classificacao AS (
                SELECT row_number() OVER (ORDER BY segundos, consultas, terminou_em, jogador_id) AS posicao, *
                FROM melhor_de_cada_um
            ), voce AS (
                SELECT posicao FROM classificacao WHERE jogador_id = :jogador
            )
            """;

    /**
     * Uma página e as colocações em volta da de quem pediu, numa passada só
     * pela classificação. A primeira linha (vazia, se nada bater) traz o total.
     */
    private static final String PAGINA = CLASSIFICACAO + """
            SELECT c.*, total.quantos AS total
            FROM (SELECT count(*) AS quantos FROM classificacao) total
            LEFT JOIN classificacao c
                   ON c.posicao BETWEEN :de AND :ate
                   OR c.posicao BETWEEN (SELECT posicao FROM voce) - :vizinhos AND (SELECT posicao FROM voce) + :vizinhos
            ORDER BY c.posicao
            """;

    private final JdbcClient sistema;
    private final RegrasDoRanking regras;

    Ranking(JdbcClient sistema, RegrasDoRanking regras) {
        this.sistema = sistema;
        this.regras = regras;
    }

    /**
     * As colocações da posição de até a posição ate, quantas pessoas já
     * resolveram o caso e, se o jogador já terminou, a colocação dele (a da
     * melhor tentativa) e as `vizinhos` colocações antes e depois dela.
     */
    Pagina pagina(long de, long ate, Optional<Jogador> jogador, int vizinhos) {
        long quem = jogador.map(Jogador::id).orElse(-1L);
        List<Colocacao> linhas = new ArrayList<>();
        long[] total = { 0 };
        Long[] posicaoDeQuem = { null };
        sistema.sql(PAGINA)
                .params(parametros())
                .param("de", de)
                .param("ate", ate)
                .param("jogador", quem)
                .param("vizinhos", vizinhos)
                .query((ResultSet linha) -> {
                    total[0] = linha.getLong("total");
                    if (linha.getObject("posicao") != null) {
                        Colocacao colocacao = colocacao(linha);
                        linhas.add(colocacao);
                        if (linha.getLong("jogador_id") == quem) {
                            posicaoDeQuem[0] = colocacao.posicao();
                        }
                    }
                });
        Optional<Colocacao> voce = Optional.ofNullable(posicaoDeQuem[0])
                .flatMap(posicao -> linhas.stream().filter(colocacao -> colocacao.posicao() == posicao).findFirst());
        List<Colocacao> daPagina = linhas.stream().filter(colocacao -> colocacao.posicao() >= de && colocacao.posicao() <= ate)
                .toList();
        List<Colocacao> emVolta = voce
                .map(eu -> linhas.stream()
                        .filter(colocacao -> Math.abs(colocacao.posicao() - eu.posicao()) <= vizinhos)
                        .toList())
                .orElse(List.of());
        return new Pagina(daPagina, total[0], voce, emVolta);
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

    private static Colocacao colocacao(ResultSet linha) throws SQLException {
        return new Colocacao(linha.getLong("posicao"), linha.getString("nome"), linha.getInt("tentativa"),
                linha.getLong("segundos"), linha.getLong("segundos_reais"), linha.getLong("consultas"),
                linha.getLong("dicas"), linha.getLong("dicas_da_resposta"), linha.getLong("erros"),
                linha.getInt("estrelas"));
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

    /** Uma página do ranking, o total de colocações e, para quem já terminou, a sua colocação e as de perto. */
    record Pagina(List<Colocacao> colocacoes, long total, Optional<Colocacao> voce, List<Colocacao> vizinhos) {
    }
}
