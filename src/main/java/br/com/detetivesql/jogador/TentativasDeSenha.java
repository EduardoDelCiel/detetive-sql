package br.com.detetivesql.jogador;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

/**
 * Freia quem tenta adivinhar a senha de uma conta: depois de 5 senhas erradas
 * em 10 minutos para o mesmo nome, as próximas tentativas são recusadas até a
 * janela passar. Entrar com a senha certa zera a contagem. Fica na memória do
 * servidor, o que basta para um servidor só.
 */
@Component
class TentativasDeSenha {

    static final int MAXIMO = 5;
    static final Duration JANELA = Duration.ofMinutes(10);

    private final Map<String, Deque<Instant>> erros = new ConcurrentHashMap<>();
    private final Clock relogio;

    TentativasDeSenha() {
        this(Clock.systemUTC());
    }

    TentativasDeSenha(Clock relogio) {
        this.relogio = relogio;
    }

    /** Se ainda dá para tentar entrar com esse nome. */
    boolean podeTentar(String nome) {
        Deque<Instant> doNome = erros.get(chave(nome));
        if (doNome == null) {
            return true;
        }
        synchronized (doNome) {
            esquecerAntigos(doNome);
            return doNome.size() < MAXIMO;
        }
    }

    void errou(String nome) {
        Deque<Instant> doNome = erros.computeIfAbsent(chave(nome), novo -> new ArrayDeque<>());
        synchronized (doNome) {
            esquecerAntigos(doNome);
            doNome.addLast(relogio.instant());
        }
    }

    void acertou(String nome) {
        erros.remove(chave(nome));
    }

    private void esquecerAntigos(Deque<Instant> doNome) {
        Instant limite = relogio.instant().minus(JANELA);
        while (!doNome.isEmpty() && doNome.peekFirst().isBefore(limite)) {
            doNome.removeFirst();
        }
    }

    private static String chave(String nome) {
        return nome == null ? "" : nome.strip().toLowerCase(Locale.ROOT);
    }
}
