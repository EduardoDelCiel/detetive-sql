package br.com.detetivesql.ranking;

import java.util.List;
import java.util.Optional;

import br.com.detetivesql.jogador.Jogador;
import br.com.detetivesql.ranking.Ranking.Colocacao;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * GET /ranking: quem resolveu o caso, do menor para o maior tempo no ranking.
 * Não precisa de token. Com o token de quem já terminou, diz também a posição
 * dessa pessoa, mesmo que ela esteja fora da lista.
 */
@RestController
class RankingController {

    private final Ranking ranking;
    private final RegrasDoRanking regras;

    RankingController(Ranking ranking, RegrasDoRanking regras) {
        this.ranking = ranking;
        this.regras = regras;
    }

    @GetMapping("/ranking")
    Classificacao ranking(Optional<Jogador> jogador) {
        return new Classificacao(ranking.primeiros(), ranking.total(), jogador.flatMap(ranking::de).orElse(null),
                new Regras(regras.porDica().toSeconds(), regras.pelaResposta().toSeconds(),
                        regras.porErro().toSeconds()));
    }

    /**
     * A lista, quantas pessoas já resolveram o caso, a colocação de quem pediu
     * (vazia sem token ou para quem ainda não terminou) e as regras do tempo.
     */
    record Classificacao(List<Colocacao> jogadores, long total, Colocacao voce, Regras regras) {
    }

    /** Quanto cada dica, a dica que mostra a resposta e cada resposta errada somam ao tempo, em segundos. */
    record Regras(long segundosPorDica, long segundosPelaResposta, long segundosPorErro) {
    }
}
