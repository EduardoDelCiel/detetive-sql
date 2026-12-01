package br.com.detetivesql.fase;

import java.util.List;

import br.com.detetivesql.fase.EsquemaDoCaso.Tabela;
import br.com.detetivesql.jogador.Jogador;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** GET /fases/atual: a pista e as tabelas da fase em que o jogador está, e só dela. */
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
        return fases.atualDo(jogador)
                .map(fase -> new FaseAtual(false, fase.numero(), fase.titulo(), fase.conceito(), fase.pista(),
                        esquema.das(fase.tabelas())))
                .orElseGet(() -> new FaseAtual(true, null, null, null, null, List.of()));
    }

    /** Sem a resposta certa, de propósito. Quando terminou é true, o caso foi resolvido. */
    record FaseAtual(boolean terminou, Integer numero, String titulo, String conceito, String pista,
            List<Tabela> tabelas) {
    }
}
