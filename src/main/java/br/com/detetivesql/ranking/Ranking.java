package br.com.detetivesql.ranking;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import br.com.detetivesql.jogador.Jogador;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * O placar de cada tentativa e os rankings, calculados no banco do sistema.
 *
 * <p>O placar de uma tentativa tem o tempo real, as consultas, as dicas, as
 * respostas erradas, o tempo do ranking (o tempo real mais o que as dicas e os
 * erros somam) e as estrelas: uma por resolver o caso, uma por resolver sem
 * abrir a dica que mostra a resposta e uma por resolver sem errar nenhuma
 * resposta. Só contam as consultas feitas durante a investigação (as feitas
 * depois de resolver ficam sem fase), e a dica que mostra a resposta é a última
 * de cada fase.
 *
 * <p>Cada caso tem o seu ranking, com a melhor tentativa de cada jogador; os
 * treinos de fase não entram. Fica na frente quem tem o menor tempo no
 * ranking; no empate, quem executou menos consultas; depois, quem terminou
 * primeiro. O ranking geral junta os casos: fica na frente quem resolveu mais
 * casos e, no empate, quem tem a menor soma dos tempos.
 */
@Repository
public class Ranking {

    /** O tempo do ranking e as estrelas de cada linha do placar. Os parâmetros são as regras, em segundos. */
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
     * O placar de poucas tentativas (as que passam no filtro, o %s), cada
     * número contado direto para cada uma. Se a tentativa não terminou, o tempo
     * conta até agora.
     */
    private static final String PLACAR_DIRETO = """
            WITH placar AS (
                SELECT t.jogador_id, t.caso, t.numero AS tentativa, t.terminou_em,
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
                FROM tentativas t
                WHERE %s
            )
            """ + COM_TEMPO_DO_RANKING;

    /** O placar de uma tentativa só, terminada ou não. */
    private static final String PLACAR_DA_TENTATIVA = PLACAR_DIRETO.formatted("t.jogador_id = :jogador AND t.numero = :tentativa")
            + """
            SELECT segundos_reais, consultas, dicas, dicas_da_resposta, erros, segundos, estrelas
            FROM com_tempo_do_ranking
            """;

    /** A melhor tentativa (não treino) de cada caso que o jogador resolveu: o que o mapa mostra. */
    private static final String MELHORES_DO_JOGADOR = PLACAR_DIRETO
            .formatted("t.jogador_id = :jogador AND t.terminou_em IS NOT NULL AND NOT t.treino") + """
            SELECT DISTINCT ON (caso) caso, segundos_reais, consultas, dicas, dicas_da_resposta, erros, segundos, estrelas
            FROM com_tempo_do_ranking
            ORDER BY caso, segundos, consultas, terminou_em, tentativa
            """;

    /**
     * O placar de todas as tentativas terminadas (sem os treinos) do caso :caso,
     * ou de todos os casos com :caso = 0, e a melhor de cada jogador em cada
     * caso. As consultas, as dicas e os erros são contados de uma vez para todas
     * as tentativas (GROUP BY), e não um por um: com milhares de jogadores, é o
     * que deixa o ranking rápido. As regras são as mesmas do PLACAR_DIRETO.
     */
    private static final String MELHOR_DE_CADA_UM = """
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
                SELECT t.jogador_id, j.nome, t.caso, t.numero AS tentativa, t.terminou_em,
                       row_number() OVER (PARTITION BY t.jogador_id, t.caso ORDER BY t.numero) AS tentativa_no_caso,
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
                WHERE t.terminou_em IS NOT NULL AND NOT t.treino AND (:caso = 0 OR t.caso = :caso)
            )
            """ + COM_TEMPO_DO_RANKING + """
            , melhor_de_cada_um AS (
                SELECT DISTINCT ON (jogador_id, caso) * FROM com_tempo_do_ranking
                ORDER BY jogador_id, caso, segundos, consultas, terminou_em, tentativa
            )
            """;

    /** A classificação de um caso: a melhor tentativa de cada jogador, com a posição. */
    private static final String CLASSIFICACAO_DO_CASO = MELHOR_DE_CADA_UM + """
            , classificacao AS (
                SELECT row_number() OVER (ORDER BY segundos, consultas, terminou_em, jogador_id) AS posicao, *
                FROM melhor_de_cada_um
            )
            """;

    /** A classificação geral: quantos casos cada um resolveu, a soma dos tempos e das estrelas. */
    private static final String CLASSIFICACAO_GERAL = MELHOR_DE_CADA_UM + """
            , por_jogador AS (
                SELECT jogador_id, min(nome) AS nome, count(*) AS casos, sum(segundos) AS segundos,
                       sum(estrelas) AS estrelas, max(terminou_em) AS terminou_em
                FROM melhor_de_cada_um
                GROUP BY jogador_id
            ), classificacao AS (
                SELECT row_number() OVER (ORDER BY casos DESC, segundos, terminou_em, jogador_id) AS posicao, *
                FROM por_jogador
            )
            """;

    /**
     * Uma página e as colocações em volta da de quem pediu, numa passada só
     * pela classificação. A primeira linha (vazia, se nada bater) traz o total.
     */
    private static final String PAGINA = """
            , voce AS (
                SELECT posicao FROM classificacao WHERE jogador_id = :jogador
            )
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

    /** Se o caso existe. */
    boolean existeCaso(int caso) {
        return sistema.sql("SELECT EXISTS (SELECT 1 FROM casos WHERE numero = ?)").params(caso).query(Boolean.class).single();
    }

    /**
     * As colocações do caso da posição de até a posição ate, quantas pessoas já
     * resolveram o caso e, se o jogador já resolveu, a colocação dele (a da
     * melhor tentativa) e as `vizinhos` colocações antes e depois dela.
     */
    Pagina<Colocacao> doCaso(int caso, long de, long ate, Optional<Jogador> jogador, int vizinhos) {
        return pagina(CLASSIFICACAO_DO_CASO, caso, de, ate, jogador, vizinhos, Ranking::colocacao);
    }

    /** O mesmo que doCaso, no ranking geral. */
    Pagina<ColocacaoGeral> geral(long de, long ate, Optional<Jogador> jogador, int vizinhos) {
        return pagina(CLASSIFICACAO_GERAL, 0, de, ate, jogador, vizinhos, Ranking::colocacaoGeral);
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

    /** O placar da melhor tentativa de cada caso que o jogador resolveu, pelo número do caso. */
    public Map<Integer, Placar> melhoresDo(long jogador) {
        Map<Integer, Placar> melhores = new HashMap<>();
        sistema.sql(MELHORES_DO_JOGADOR)
                .params(parametros())
                .param("jogador", jogador)
                .query((ResultSet linha) -> {
                    melhores.put(linha.getInt("caso"), new Placar(linha.getLong("segundos_reais"),
                            linha.getLong("consultas"), linha.getLong("dicas"), linha.getLong("dicas_da_resposta"),
                            linha.getLong("erros"), linha.getLong("segundos"), linha.getInt("estrelas")));
                });
        return melhores;
    }

    private <T> Pagina<T> pagina(String classificacao, int caso, long de, long ate, Optional<Jogador> jogador,
            int vizinhos, Leitor<T> leitor) {
        long quem = jogador.map(Jogador::id).orElse(-1L);
        List<Linha<T>> linhas = new ArrayList<>();
        long[] total = { 0 };
        sistema.sql(classificacao + PAGINA)
                .params(parametros())
                .param("caso", caso)
                .param("de", de)
                .param("ate", ate)
                .param("jogador", quem)
                .param("vizinhos", vizinhos)
                .query((ResultSet linha) -> {
                    total[0] = linha.getLong("total");
                    if (linha.getObject("posicao") != null) {
                        linhas.add(new Linha<>(linha.getLong("posicao"), linha.getLong("jogador_id") == quem,
                                leitor.ler(linha)));
                    }
                });
        Optional<Linha<T>> eu = linhas.stream().filter(Linha::ehQuemPediu).findFirst();
        List<T> daPagina = linhas.stream()
                .filter(linha -> linha.posicao() >= de && linha.posicao() <= ate)
                .map(Linha::colocacao)
                .toList();
        List<T> emVolta = eu
                .map(voce -> linhas.stream()
                        .filter(linha -> Math.abs(linha.posicao() - voce.posicao()) <= vizinhos)
                        .map(Linha::colocacao)
                        .toList())
                .orElse(List.of());
        return new Pagina<>(daPagina, total[0], eu.map(Linha::colocacao), emVolta);
    }

    /** As regras, em segundos, para os parâmetros do placar. */
    private Map<String, Object> parametros() {
        return Map.of(
                "porDica", regras.porDica().toSeconds(),
                "pelaResposta", regras.pelaResposta().toSeconds(),
                "porErro", regras.porErro().toSeconds());
    }

    private static Colocacao colocacao(ResultSet linha) throws SQLException {
        return new Colocacao(linha.getLong("posicao"), linha.getString("nome"), linha.getInt("tentativa_no_caso"),
                linha.getLong("segundos"), linha.getLong("segundos_reais"), linha.getLong("consultas"),
                linha.getLong("dicas"), linha.getLong("dicas_da_resposta"), linha.getLong("erros"),
                linha.getInt("estrelas"));
    }

    private static ColocacaoGeral colocacaoGeral(ResultSet linha) throws SQLException {
        return new ColocacaoGeral(linha.getLong("posicao"), linha.getString("nome"), linha.getInt("casos"),
                linha.getLong("segundos"), linha.getInt("estrelas"));
    }

    @FunctionalInterface
    private interface Leitor<T> {
        T ler(ResultSet linha) throws SQLException;
    }

    private record Linha<T>(long posicao, boolean ehQuemPediu, T colocacao) {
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
     * Uma linha do ranking de um caso: a melhor tentativa do jogador. tentativa
     * diz qual foi entre as do caso (a primeira é 1); os outros campos são os do
     * {@link Placar} dela.
     */
    record Colocacao(long posicao, String nome, int tentativa, long segundos, long segundosReais, long consultas,
            long dicas, long dicasDaResposta, long erros, int estrelas) {
    }

    /** Uma linha do ranking geral: quantos casos a pessoa resolveu, a soma dos tempos e das estrelas. */
    record ColocacaoGeral(long posicao, String nome, int casos, long segundos, int estrelas) {
    }

    /** Uma página do ranking, o total de colocações e, para quem já terminou, a sua colocação e as de perto. */
    record Pagina<T>(List<T> colocacoes, long total, Optional<T> voce, List<T> vizinhos) {
    }
}
