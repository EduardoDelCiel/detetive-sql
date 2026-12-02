package br.com.detetivesql.ranking;

import java.util.List;
import java.util.Optional;

import br.com.detetivesql.api.PedidoRecusadoException;
import br.com.detetivesql.jogador.Jogador;
import br.com.detetivesql.ranking.Ranking.Colocacao;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * GET /ranking: quem resolveu o caso, do menor para o maior tempo no ranking,
 * com a melhor tentativa de cada um. Não precisa de token. Com o token de quem
 * já terminou, diz também a posição dessa pessoa, mesmo que ela esteja fora da
 * lista, e quem está logo antes e logo depois dela.
 *
 * <p>O ranking não tem limite de colocações: a lista vem em páginas, e
 * {@code depois-de} pede a página seguinte (depois-de=10 traz da 11ª em diante).
 */
@RestController
class RankingController {

    /** Quantas colocações antes e depois da pessoa vêm em vizinhos. */
    private static final int VIZINHOS = 2;

    private final Ranking ranking;
    private final RegrasDoRanking regras;

    RankingController(Ranking ranking, RegrasDoRanking regras) {
        this.ranking = ranking;
        this.regras = regras;
    }

    @GetMapping("/ranking")
    Classificacao ranking(Optional<Jogador> jogador, @RequestParam(name = "depois-de", defaultValue = "0") long depoisDe) {
        if (depoisDe < 0) {
            throw new PedidoRecusadoException("depois-de precisa ser uma posição: 0 ou mais.", HttpStatus.BAD_REQUEST);
        }
        Optional<Colocacao> voce = jogador.flatMap(ranking::de);
        List<Colocacao> vizinhos = voce
                .map(colocacao -> ranking.entre(colocacao.posicao() - VIZINHOS, colocacao.posicao() + VIZINHOS))
                .orElse(List.of());
        return new Classificacao(ranking.entre(depoisDe + 1, depoisDe + regras.tamanho()), ranking.total(),
                voce.orElse(null), vizinhos,
                new Regras(regras.porDica().toSeconds(), regras.pelaResposta().toSeconds(),
                        regras.porErro().toSeconds()));
    }

    /**
     * Uma página da lista, quantas pessoas já resolveram o caso, a colocação de
     * quem pediu (vazia sem token ou para quem ainda não terminou), as
     * colocações em volta da dela e as regras do tempo.
     */
    record Classificacao(List<Colocacao> jogadores, long total, Colocacao voce, List<Colocacao> vizinhos,
            Regras regras) {
    }

    /** Quanto cada dica, a dica que mostra a resposta e cada resposta errada somam ao tempo, em segundos. */
    record Regras(long segundosPorDica, long segundosPelaResposta, long segundosPorErro) {
    }
}
