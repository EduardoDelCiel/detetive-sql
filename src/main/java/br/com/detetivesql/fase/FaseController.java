package br.com.detetivesql.fase;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import br.com.detetivesql.fase.EsquemaDoCaso.Tabela;
import br.com.detetivesql.jogador.Jogador;
import br.com.detetivesql.ranking.Ranking;
import br.com.detetivesql.ranking.Ranking.Placar;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * GET /fases/atual: a pista e as tabelas da fase em que o jogador está, e só
 * dela, as dicas que ele já abriu nessa fase e os dados da investigação para o
 * HUD. Quem já resolveu o caso recebe o epílogo e o placar da tentativa, com as
 * estrelas.
 */
@RestController
class FaseController {

    private final Fases fases;
    private final EsquemaDoCaso esquema;
    private final Dicas dicas;
    private final Ranking ranking;

    FaseController(Fases fases, EsquemaDoCaso esquema, Dicas dicas, Ranking ranking) {
        this.fases = fases;
        this.esquema = esquema;
        this.dicas = dicas;
        this.ranking = ranking;
    }

    @GetMapping("/fases/atual")
    FaseAtual atual(Jogador jogador) {
        Investigacao investigacao = Investigacao.de(jogador, ranking.daTentativa(jogador));
        return fases.atualDo(jogador)
                .map(fase -> new FaseAtual(false, fase.numero(), fase.titulo(), fase.conceito(), fase.pista(),
                        esquema.das(fase.tabelas()), dicas.abertas(jogador, fase.numero()), dicas.total(fase.numero()),
                        investigacao, null))
                .orElseGet(() -> new FaseAtual(true, null, null, null, null, List.of(), List.of(), 0, investigacao,
                        fases.epilogo()));
    }

    /**
     * Sem a resposta certa, de propósito: ela só aparece na dica 4, e só para
     * quem abriu as dicas em ordem. Quando terminou é true, o caso foi
     * resolvido, a fase vem vazia e o epílogo vem preenchido.
     */
    record FaseAtual(boolean terminou, Integer numero, String titulo, String conceito, String pista,
            List<Tabela> tabelas, List<Dica> dicas, int totalDeDicas, Investigacao investigacao, String epilogo) {
    }

    /**
     * A tentativa atual: quem joga, qual tentativa é (a primeira é 1), desde
     * quando, quantas consultas já mandou, quantas dicas abriu (e quantas delas
     * mostraram a resposta) e quantas respostas errou.
     *
     * <p>segundos é o tempo de investigação até o fim do caso, ou até agora, pelo
     * relógio do servidor: o navegador só continua a contagem a partir dele, e um
     * celular com a hora errada não muda o tempo mostrado. segundosNoRanking é
     * esse tempo mais o que as dicas e os erros somam. As estrelas (de 1 a 3)
     * valem para o fim do caso: uma por resolver, uma por não abrir a dica que
     * mostra a resposta e uma por não errar nenhuma resposta.
     */
    record Investigacao(String agente, int tentativa, Instant comecouEm, Instant terminouEm, long segundos,
            long consultas, long dicas, long dicasDaResposta, long erros, long segundosNoRanking, int estrelas) {

        static Investigacao de(Jogador jogador, Placar placar) {
            Instant fim = jogador.terminou() ? jogador.terminouEm() : Instant.now();
            long segundos = Math.max(0, Duration.between(jogador.comecouEm(), fim).toSeconds());
            long somado = placar.segundos() - placar.segundosReais();
            return new Investigacao(jogador.nome(), jogador.tentativa(), jogador.comecouEm(), jogador.terminouEm(),
                    segundos, placar.consultas(), placar.dicas(), placar.dicasDaResposta(), placar.erros(),
                    segundos + somado, placar.estrelas());
        }
    }
}
