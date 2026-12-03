package br.com.detetivesql.config;

import java.util.List;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

/**
 * Na subida da aplicação, confere se as senhas dos bancos foram definidas,
 * consulta os dois bancos e registra no log em qual banco e com qual usuário
 * cada conexão entrou. Se faltar uma senha ou algum banco não responder, a
 * aplicação não sobe, e o motivo aparece no log.
 */
@Component
public class VerificacaoDosBancos implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(VerificacaoDosBancos.class);

    private final JdbcClient sistema;
    private final JdbcClient caso;
    private final JdbcClient jogador;
    private final Environment ambiente;

    VerificacaoDosBancos(JdbcClient sistema, @Qualifier("caso") JdbcClient caso,
            @Qualifier("jogador") DataSource jogador, Environment ambiente) {
        this.sistema = sistema;
        this.caso = caso;
        this.jogador = JdbcClient.create(jogador);
        this.ambiente = ambiente;
    }

    public List<Conexao> verificar() {
        return List.of(consultar("sistema", sistema), consultar("caso", caso), consultar("jogador", jogador));
    }

    @Override
    public void run(ApplicationArguments args) {
        exigirSenha("spring.datasource.password", "SISTEMA_DB_PASSWORD");
        exigirSenha("detetive.caso.datasource.password", "CASO_DB_PASSWORD");
        exigirSenha("detetive.jogador.datasource.password", "JOGADOR_DB_PASSWORD");
        for (Conexao conexao : verificar()) {
            log.info("Conexão do {} pronta: banco {} com o usuário {} (PostgreSQL {})",
                    conexao.nome(), conexao.banco(), conexao.usuario(), conexao.versao());
        }
        avisarSeAsMensagensNaoForemEmIngles();
    }

    /**
     * O TradutorDeErros reconhece as mensagens do banco em inglês. No Docker,
     * o 01-criar-bancos.sh garante isso; num banco sem superusuário, como o
     * Neon, vale o que o servidor usa, e aqui fica registrado se não for inglês.
     */
    private void avisarSeAsMensagensNaoForemEmIngles() {
        String idioma = jogador.sql("SELECT current_setting('lc_messages')").query(String.class).single();
        if (!idioma.isEmpty() && !idioma.matches("(?i)(C|POSIX|en)([._].*)?")) {
            log.warn("O banco escreve as mensagens de erro em {} (lc_messages), e não em inglês: algumas "
                    + "explicações de erro para o jogador podem sair sem tradução.", idioma);
        }
    }

    /**
     * Sem esta conferência, uma variável que falta chega ao banco como o texto
     * "${SISTEMA_DB_PASSWORD}", e o erro vira um confuso "password
     * authentication failed".
     */
    private void exigirSenha(String propriedade, String variavel) {
        try {
            if (StringUtils.hasText(ambiente.getProperty(propriedade))) {
                return;
            }
        }
        catch (IllegalArgumentException variavelNaoDefinida) {
            // cai na mensagem abaixo
        }
        throw new IllegalStateException("Falta a variável " + variavel
                + ". Em desenvolvimento, crie o arquivo .env a partir do .env.example.");
    }

    private Conexao consultar(String nome, JdbcClient jdbc) {
        return jdbc.sql("""
                        SELECT current_database() AS banco,
                               current_user AS usuario,
                               current_setting('server_version') AS versao
                        """)
                .query((linha, numero) -> new Conexao(nome,
                        linha.getString("banco"), linha.getString("usuario"), linha.getString("versao")))
                .single();
    }

    public record Conexao(String nome, String banco, String usuario, String versao) {
    }
}
