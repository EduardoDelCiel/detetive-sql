package br.com.detetivesql.ranking;

import java.util.List;
import java.util.Optional;

import br.com.detetivesql.api.PedidoRecusadoException;
import br.com.detetivesql.jogador.Jogador;
import br.com.detetivesql.ranking.Ranking.Colocacao;
import br.com.detetivesql.ranking.Ranking.ColocacaoGeral;
import br.com.detetivesql.ranking.Ranking.Pagina;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Os rankings. Não precisam de token; com o token de quem já resolveu, dizem
 * também a posição dessa pessoa, mesmo fora da lista, e quem está logo antes e
 * logo depois dela. Nenhum ranking tem limite de colocações: a lista vem em
 * páginas, e {@code depois-de} pede a seguinte (depois-de=10 traz da 11ª em
 * diante).
 *
 * <ul>
 * <li>GET /ranking?caso=2: o ranking de um caso (sem caso, o 1), com a melhor
 * tentativa de cada um.</li>
 * <li>GET /ranking/geral: quem resolveu mais casos e, no empate, a menor soma dos
 * tempos.</li>
 * </ul>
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
    Classificacao ranking(Optional<Jogador> jogador, @RequestParam(defaultValue = "1") int caso,
            @RequestParam(name = "depois-de", defaultValue = "0") long depoisDe) {
        validar(depoisDe);
        if (!ranking.existeCaso(caso)) {
            throw new PedidoRecusadoException("Esse caso não existe.", HttpStatus.NOT_FOUND);
        }
        Pagina<Colocacao> pagina = ranking.doCaso(caso, depoisDe + 1, depoisDe + regras.tamanho(), jogador, VIZINHOS);
        return new Classificacao(caso, pagina.colocacoes(), pagina.total(), pagina.voce().orElse(null),
                pagina.vizinhos(), regras());
    }

    @GetMapping("/ranking/geral")
    ClassificacaoGeral geral(Optional<Jogador> jogador,
            @RequestParam(name = "depois-de", defaultValue = "0") long depoisDe) {
        validar(depoisDe);
        Pagina<ColocacaoGeral> pagina = ranking.geral(depoisDe + 1, depoisDe + regras.tamanho(), jogador, VIZINHOS);
        return new ClassificacaoGeral(pagina.colocacoes(), pagina.total(), pagina.voce().orElse(null),
                pagina.vizinhos(), regras());
    }

    private static void validar(long depoisDe) {
        if (depoisDe < 0) {
            throw new PedidoRecusadoException("depois-de precisa ser uma posição: 0 ou mais.", HttpStatus.BAD_REQUEST);
        }
    }

    private Regras regras() {
        return new Regras(regras.porDica().toSeconds(), regras.pelaResposta().toSeconds(), regras.porErro().toSeconds());
    }

    /**
     * Uma página do ranking do caso, quantas pessoas já o resolveram, a
     * colocação de quem pediu (vazia sem token ou para quem ainda não resolveu),
     * as colocações em volta da dela e as regras do tempo.
     */
    record Classificacao(int caso, List<Colocacao> jogadores, long total, Colocacao voce, List<Colocacao> vizinhos,
            Regras regras) {
    }

    /** O mesmo, no ranking geral. */
    record ClassificacaoGeral(List<ColocacaoGeral> jogadores, long total, ColocacaoGeral voce,
            List<ColocacaoGeral> vizinhos, Regras regras) {
    }

    /** Quanto cada dica, a dica que mostra a resposta e cada resposta errada somam ao tempo, em segundos. */
    record Regras(long segundosPorDica, long segundosPelaResposta, long segundosPorErro) {
    }
}
