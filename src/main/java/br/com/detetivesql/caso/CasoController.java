package br.com.detetivesql.caso;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import br.com.detetivesql.jogador.Jogador;
import br.com.detetivesql.ranking.Ranking;
import br.com.detetivesql.ranking.Ranking.Placar;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * O mapa da campanha e as ações dele.
 *
 * <ul>
 * <li>GET /casos: os casos, na ordem (número, título e lugar). Não precisa de
 * token: é o que a janela do ranking usa nas abas.</li>
 * <li>GET /mapa: os casos, na ordem, com o que o jogador já fez em cada um e em
 * cada fase.</li>
 * <li>POST /casos/{caso}/abrir: abre o caso (continua a investigação, mostra o
 * resultado de quem já resolveu ou começa a primeira). Caso trancado: 409.</li>
 * <li>POST /casos/{caso}/fases/{ordem}/treino: joga de novo uma fase já
 * resolvida, sem valer no ranking.</li>
 * </ul>
 */
@RestController
class CasoController {

    private final Casos casos;
    private final Investigacoes investigacoes;
    private final Ranking ranking;
    private final JdbcClient sistema;

    CasoController(Casos casos, Investigacoes investigacoes, Ranking ranking, JdbcClient sistema) {
        this.casos = casos;
        this.investigacoes = investigacoes;
        this.ranking = ranking;
        this.sistema = sistema;
    }

    @GetMapping("/casos")
    List<CasoResumido> casos() {
        return casos.todos().stream().map(caso -> new CasoResumido(caso.numero(), caso.titulo(), caso.lugar())).toList();
    }

    @GetMapping("/mapa")
    Mapa mapa(Jogador jogador) {
        Map<Integer, Placar> melhores = ranking.melhoresDo(jogador.id());
        Set<Integer> resolvidos = new HashSet<>();
        Set<Integer> emAndamento = new HashSet<>();
        sistema.sql("""
                        SELECT caso, bool_or(terminou_em IS NOT NULL) AS resolvido, bool_or(terminou_em IS NULL) AS aberto
                        FROM tentativas WHERE jogador_id = ? AND NOT treino GROUP BY caso
                        """)
                .params(jogador.id())
                .query(linha -> {
                    if (linha.getBoolean("resolvido")) {
                        resolvidos.add(linha.getInt("caso"));
                    }
                    if (linha.getBoolean("aberto")) {
                        emAndamento.add(linha.getInt("caso"));
                    }
                });
        Map<Integer, List<FaseNoMapa>> fases = new HashMap<>();
        sistema.sql("""
                        SELECT f.caso, f.ordem, f.titulo, f.conceito,
                               coalesce(bool_or(p.concluida_em IS NOT NULL), false) AS concluida,
                               coalesce(bool_or(p.fase IS NOT NULL AND p.concluida_em IS NULL
                                                AND t.terminou_em IS NULL), false) AS atual,
                               coalesce(bool_or(p.fase IS NOT NULL), false) AS liberada
                        FROM fases f
                        LEFT JOIN (progresso p JOIN tentativas t
                                   ON t.jogador_id = p.jogador_id AND t.numero = p.tentativa AND NOT t.treino)
                               ON p.fase = f.numero AND p.jogador_id = ?
                        GROUP BY f.caso, f.ordem, f.titulo, f.conceito
                        ORDER BY f.caso, f.ordem
                        """)
                .params(jogador.id())
                .query(linha -> {
                    fases.computeIfAbsent(linha.getInt("caso"), caso -> new ArrayList<>())
                            .add(new FaseNoMapa(linha.getInt("ordem"), linha.getString("titulo"), linha.getString("conceito"),
                                    linha.getBoolean("concluida"), linha.getBoolean("atual"), linha.getBoolean("liberada")));
                });
        List<CasoNoMapa> noMapa = new ArrayList<>();
        for (Caso caso : casos.todos()) {
            boolean liberado = caso.numero() == 1 || resolvidos.contains(caso.numero() - 1);
            Placar melhor = melhores.get(caso.numero());
            noMapa.add(new CasoNoMapa(caso.numero(), caso.titulo(), caso.lugar(), liberado,
                    resolvidos.contains(caso.numero()), emAndamento.contains(caso.numero()),
                    melhor == null ? null : melhor.estrelas(), melhor == null ? null : melhor.segundos(),
                    liberado ? caso.historia() : null, fases.getOrDefault(caso.numero(), List.of())));
        }
        return new Mapa(jogador.nome(), jogador.investigando() ? jogador.caso() : null, noMapa);
    }

    @PostMapping("/casos/{caso}/abrir")
    Abertura abrir(Jogador jogador, @PathVariable int caso) {
        investigacoes.abrir(jogador, caso);
        return new Abertura(caso, false);
    }

    @PostMapping("/casos/{caso}/fases/{ordem}/treino")
    @ResponseStatus(HttpStatus.CREATED)
    Abertura treinar(Jogador jogador, @PathVariable int caso, @PathVariable int ordem) {
        investigacoes.treinar(jogador, caso, ordem);
        return new Abertura(caso, true);
    }

    /** Um caso na lista pública: o número, o título e onde ele acontece. */
    record CasoResumido(int numero, String titulo, String lugar) {
    }

    /** O mapa: quem joga, o caso aberto por último (vazio se nenhum) e os casos, na ordem. */
    record Mapa(String agente, Integer casoAtual, List<CasoNoMapa> casos) {
    }

    /**
     * Um caso no mapa. liberado diz se ele já pode ser aberto (o 1 sempre; os
     * outros, depois de resolver o anterior). estrelas e segundos são da melhor
     * tentativa, para quem já resolveu. A história só vem nos casos liberados.
     */
    record CasoNoMapa(int numero, String titulo, String lugar, boolean liberado, boolean resolvido,
            boolean emAndamento, Integer estrelas, Long segundos, String historia, List<FaseNoMapa> fases) {
    }

    /**
     * Uma fase no mapa: concluida se o jogador já a resolveu em alguma tentativa,
     * atual se é a fase aberta da investigação em andamento, liberada se ele já
     * chegou nela. Só as concluídas podem ser treinadas.
     */
    record FaseNoMapa(int ordem, String titulo, String conceito, boolean concluida, boolean atual,
            boolean liberada) {
    }

    /** O caso que foi aberto e se a tentativa é um treino. */
    record Abertura(int caso, boolean treino) {
    }
}
