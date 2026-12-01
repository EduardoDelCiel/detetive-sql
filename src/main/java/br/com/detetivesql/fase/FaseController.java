package br.com.detetivesql.fase;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import br.com.detetivesql.fase.EsquemaDoCaso.Tabela;
import br.com.detetivesql.jogador.Jogador;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * GET /fases/atual: a pista e as tabelas da fase em que o jogador está, e só
 * dela, mais os dados da investigação para o HUD. Quem já resolveu o caso
 * recebe o epílogo.
 */
@RestController
class FaseController {

    private final Fases fases;
    private final EsquemaDoCaso esquema;

    FaseController(Fases fases, EsquemaDoCaso esquema) {
        this.fases = fases;
        this.esquema = esquema;
    }

    @GetMapping("/fases/atual")
    FaseAtual atual(Jogador jogador) {
        Investigacao investigacao = Investigacao.de(jogador, fases.consultasDo(jogador));
        return fases.atualDo(jogador)
                .map(fase -> new FaseAtual(false, fase.numero(), fase.titulo(), fase.conceito(), fase.pista(),
                        esquema.das(fase.tabelas()), investigacao, null))
                .orElseGet(() -> new FaseAtual(true, null, null, null, null, List.of(), investigacao, fases.epilogo()));
    }

    /**
     * Sem a resposta certa, de propósito. Quando terminou é true, o caso foi
     * resolvido, a fase vem vazia e o epílogo vem preenchido.
     */
    record FaseAtual(boolean terminou, Integer numero, String titulo, String conceito, String pista,
            List<Tabela> tabelas, Investigacao investigacao, String epilogo) {
    }

    /**
     * Para o HUD: quem joga, desde quando e quantas consultas já mandou.
     * segundos é o tempo de investigação até o fim do caso, ou até agora, pelo
     * relógio do servidor: o navegador só continua a contagem a partir dele, e
     * um celular com a hora errada não muda o tempo mostrado.
     */
    record Investigacao(String agente, Instant comecouEm, Instant terminouEm, long segundos, long consultas) {

        static Investigacao de(Jogador jogador, long consultas) {
            Instant fim = jogador.terminou() ? jogador.terminouEm() : Instant.now();
            long segundos = Math.max(0, Duration.between(jogador.comecouEm(), fim).toSeconds());
            return new Investigacao(jogador.nome(), jogador.comecouEm(), jogador.terminouEm(), segundos, consultas);
        }
    }
}
