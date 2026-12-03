package br.com.detetivesql;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.List;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

/**
 * Uma partida inteira pela API, do cadastro até o culpado, como um jogador
 * faria: cada resposta sai do resultado das consultas dele.
 */
class PartidaCompletaTests extends TesteComBancoDeDados {

    @Autowired
    JdbcClient sistema;

    @Test
    void doCadastroAteOCulpado() {
        // Cadastro: o tempo começa
        MvcTestResult cadastro = mvc.post().uri("/jogadores").contentType(MediaType.APPLICATION_JSON)
                .content(json("nome", "Sherlock da Silva")).exchange();
        assertThat(cadastro).hasStatus(HttpStatus.CREATED);
        String token = JsonPath.read(corpo(cadastro), "$.token");

        // No mapa, a pessoa abre o caso 1: o relógio do caso começa aqui
        assertThat(abrirCaso(token, 1)).hasStatusOk();

        // Fase 1 (WHERE): quais crachás entraram na sala entre 22h e 23h?
        assertThat(faseAtual(token)).bodyJson().extractingPath("$.titulo").isEqualTo("A porta que lembra de tudo");
        List<String> crachas = primeiraColuna(consultar(token, """
                SELECT DISTINCT cracha FROM acessos
                WHERE local = 'Sala do Troféu' AND resultado = 'liberado'
                  AND data_hora BETWEEN '2026-11-13 22:00' AND '2026-11-13 23:00'
                """));
        assertThat(responder(token, "BZ-0190")).bodyJson().extractingPath("$.acertou").isEqualTo(false);
        assertThat(responder(token, String.join(", ", crachas)))
                .bodyJson().isLenientlyEqualTo("{\"acertou\": true, \"terminou\": false}");

        // Fase 2 (JOIN): de quem é o crachá que entrou depois que a Zuleide viu o pato?
        assertThat(faseAtual(token)).bodyJson().extractingPath("$.titulo").isEqualTo("Cada um com sua versão");
        List<String> dono = primeiraColuna(consultar(token, """
                SELECT p.nome FROM acessos a JOIN pessoas p ON p.cracha = a.cracha
                WHERE a.local = 'Sala do Troféu' AND a.resultado = 'liberado'
                  AND a.data_hora > '2026-11-13 22:35:48' AND a.data_hora <= '2026-11-13 23:00'
                """));
        assertThat(responder(token, dono.getFirst())).bodyJson().extractingPath("$.acertou").isEqualTo(true);

        // Fase 3 (datas e subconsultas): quem comprou a mochila e estava no almoço de quarta?
        assertThat(faseAtual(token)).bodyJson().extractingPath("$.titulo").isEqualTo("A mochila verde-limão");
        List<String> suspeitos = primeiraColuna(consultar(token, """
                SELECT DISTINCT p.nome FROM compras c JOIN pessoas p ON p.id = c.pessoa_id
                WHERE c.produto = 'Mochila Bug Zero verde-limão'
                  AND c.data_hora >= '2026-11-13' AND c.data_hora < '2026-11-13 22:50'
                  AND p.cracha IN (SELECT cracha FROM acessos WHERE local = 'Refeitório'
                                   AND data_hora BETWEEN '2026-11-11 12:00' AND '2026-11-11 13:00')
                """));
        assertThat(responder(token, String.join("; ", suspeitos))).bodyJson().extractingPath("$.acertou").isEqualTo(true);

        // Fase 4 (GROUP BY): entre eles, quem mais esteve na sala na semana do evento?
        assertThat(faseAtual(token)).bodyJson().extractingPath("$.titulo").isEqualTo("Quem rondava o pato");
        List<String> ranking = primeiraColuna(consultar(token, """
                SELECT p.nome FROM acessos a JOIN pessoas p ON p.cracha = a.cracha
                WHERE a.local = 'Sala do Troféu' AND a.resultado = 'liberado'
                  AND a.data_hora >= '2026-11-09' AND a.data_hora < '2026-11-16'
                  AND p.nome IN ('%s')
                GROUP BY p.nome ORDER BY count(*) DESC
                """.formatted(String.join("', '", suspeitos))));
        assertThat(ranking.getFirst()).isEqualTo("Murilo Tavares");
        assertThat(responder(token, ranking.getFirst()))
                .bodyJson().isLenientlyEqualTo("{\"acertou\": true, \"terminou\": true}");

        // Caso resolvido
        assertThat(faseAtual(token)).bodyJson().extractingPath("$.terminou").isEqualTo(true);
        assertThat(registro(token, """
                SELECT j.nome || ' terminou: ' || (SELECT t.terminou_em > t.comecou_em FROM tentativas t
                                                   WHERE t.jogador_id = j.id AND t.numero = 1)
                       || ' | consultas: ' || (SELECT count(*) FROM consultas c WHERE c.jogador_id = j.id AND c.deu_certo)
                       || ' | respostas: ' || (SELECT count(*) FROM respostas r WHERE r.jogador_id = j.id)
                       || ' | fases concluídas: ' || (SELECT count(*) FROM progresso p
                                                      WHERE p.jogador_id = j.id AND p.concluida_em IS NOT NULL)
                FROM jogadores j WHERE j.token_hash = ?
                """))
                .isEqualTo("Sherlock da Silva terminou: true | consultas: 4 | respostas: 5 | fases concluídas: 4");
        assertThat(registro(token, """
                SELECT string_agg(c.fase::text, ',' ORDER BY c.id) FROM consultas c
                JOIN jogadores j ON j.id = c.jogador_id WHERE j.token_hash = ?
                """))
                .isEqualTo("1,2,3,4");
    }

    @Test
    void oCaso2SoAbreDepoisDoCaso1EVaiAteACulpada() {
        String token = cadastrarSemAbrir("Miss Marple Gateira");

        // Como no Mario World: o caso 2 só abre para quem resolveu o caso 1
        assertThat(abrirCaso(token, 2)).hasStatus(HttpStatus.CONFLICT);
        assertThat(abrirCaso(token, 1)).hasStatusOk();
        for (String resposta : List.of("BZ-0001, BZ-0256, BZ-0315, BZ-0777", "Otávio Prates",
                "Diego Fontes, Murilo Tavares, Renata Kobayashi", "Murilo Tavares")) {
            assertThat(responder(token, resposta)).bodyJson().extractingPath("$.acertou").isEqualTo(true);
        }
        assertThat(abrirCaso(token, 2)).hasStatusOk();

        // Fase 1 (ILIKE, ORDER BY e LIMIT): quem postou a última foto do Pipoca antes do sumiço?
        assertThat(faseAtual(token)).bodyJson().extractingPath("$.titulo").isEqualTo("A última foto");
        List<String> fotografa = primeiraColuna(consultar(token, """
                SELECT autor FROM posts
                WHERE texto ILIKE '%#pipocaogato%' AND data_hora < '2026-11-22 15:20'
                ORDER BY data_hora DESC LIMIT 1
                """));
        // O LIKE com maiúsculas acha a Bruna: resposta errada
        assertThat(responder(token, "Bruna Teles")).bodyJson().extractingPath("$.acertou").isEqualTo(false);
        assertThat(responder(token, fotografa.getFirst()))
                .bodyJson().isLenientlyEqualTo("{\"acertou\": true, \"terminou\": false}");

        // Fase 2 (JOIN com horários): quem estava na fantasia do Urso Bolota às 15h12 de domingo?
        assertThat(faseAtual(token)).bodyJson().extractingPath("$.titulo").isEqualTo("O urso na foto");
        List<String> urso = primeiraColuna(consultar(token, """
                SELECT p.nome FROM escala e JOIN pessoas p ON p.id = e.pessoa_id
                WHERE e.posto = 'Urso Bolota' AND '2026-11-22 15:12:30' BETWEEN e.inicio AND e.fim
                """));
        assertThat(responder(token, urso.getFirst())).bodyJson().extractingPath("$.acertou").isEqualTo(true);

        // Fase 3 (UNION): quem saiu do parque, por qualquer portão, entre 15h25 e 15h35?
        assertThat(faseAtual(token)).bodyJson().extractingPath("$.titulo").isEqualTo("A cesta de piquenique");
        List<String> suspeitos = primeiraColuna(consultar(token, """
                SELECT p.nome FROM (
                    SELECT pessoa_id, data_hora, sentido FROM catraca_norte
                    UNION ALL
                    SELECT pessoa_id, data_hora, sentido FROM catraca_sul
                ) c JOIN pessoas p ON p.id = c.pessoa_id
                WHERE c.sentido = 'saída' AND c.data_hora BETWEEN '2026-11-22 15:25' AND '2026-11-22 15:35'
                """));
        assertThat(suspeitos).hasSize(4);
        assertThat(responder(token, String.join(", ", suspeitos))).bodyJson().extractingPath("$.acertou").isEqualTo(true);

        // Fase 4 (COUNT(DISTINCT) e HAVING): entre eles, quem votou de mais de um aparelho?
        assertThat(faseAtual(token)).bodyJson().extractingPath("$.titulo").isEqualTo("Um voto, muitos celulares");
        List<String> culpada = primeiraColuna(consultar(token, """
                SELECT p.nome FROM votos v JOIN pessoas p ON p.id = v.pessoa_id
                WHERE p.nome IN ('%s')
                GROUP BY p.nome HAVING COUNT(DISTINCT v.aparelho) > 1
                """.formatted(String.join("', '", suspeitos))));
        assertThat(culpada).containsExactly("Regina Albuquerque");
        assertThat(responder(token, culpada.getFirst()))
                .bodyJson().isLenientlyEqualTo("{\"acertou\": true, \"terminou\": true}");

        // Caso 2 resolvido: as consultas ficaram nas fases 5 a 8
        assertThat(faseAtual(token)).bodyJson().extractingPath("$.terminou").isEqualTo(true);
        assertThat(registro(token, """
                SELECT string_agg(c.fase::text, ',' ORDER BY c.id) FROM consultas c
                JOIN jogadores j ON j.id = c.jogador_id WHERE j.token_hash = ?
                """))
                .isEqualTo("5,6,7,8");
    }

    @Test
    void oCaso3SoAbreDepoisDoCaso2EVaiAteOFantasma() {
        String token = cadastrar("Hercule Pincel");
        for (String resposta : List.of("BZ-0001, BZ-0256, BZ-0315, BZ-0777", "Otávio Prates",
                "Diego Fontes, Murilo Tavares, Renata Kobayashi", "Murilo Tavares")) {
            assertThat(responder(token, resposta)).bodyJson().extractingPath("$.acertou").isEqualTo(true);
        }

        // Resolver o caso 1 abre o caso 2, mas ainda não o 3
        assertThat(abrirCaso(token, 3)).hasStatus(HttpStatus.CONFLICT);
        assertThat(abrirCaso(token, 2)).hasStatusOk();
        for (String resposta : List.of("Cíntia Moraes", "Juca Pereira",
                "Carla Dutra, Henrique Sá, Osvaldo Brito, Regina Albuquerque", "Regina Albuquerque")) {
            assertThat(responder(token, resposta)).bodyJson().extractingPath("$.acertou").isEqualTo(true);
        }
        assertThat(abrirCaso(token, 3)).hasStatusOk();

        // Fase 1 (EXCEPT): que pigmento está no quadro de hoje e não estava na Dama de 2019?
        assertThat(faseAtual(token)).bodyJson().extractingPath("$.titulo").isEqualTo("O azul que não existia");
        List<String> pigmento = primeiraColuna(consultar(token, """
                SELECT pigmento FROM amostras WHERE obra = 'A Dama de Azul' AND data = '2026-11-29'
                EXCEPT
                SELECT pigmento FROM amostras WHERE obra = 'A Dama de Azul' AND data < '2026-01-01'
                """));
        // Com o EXCEPT na ordem trocada, sobra o azul de 2019: resposta errada
        assertThat(responder(token, "azul-da-prússia")).bodyJson().extractingPath("$.acertou").isEqualTo(false);
        assertThat(responder(token, pigmento.getFirst()))
                .bodyJson().isLenientlyEqualTo("{\"acertou\": true, \"terminou\": false}");

        // Fase 2 (IS NULL): quem não devolveu a lanterna no sábado?
        assertThat(faseAtual(token)).bodyJson().extractingPath("$.titulo").isEqualTo("Uma luz no escuro");
        List<String> semLanterna = primeiraColuna(consultar(token, """
                SELECT p.nome FROM lanternas l JOIN pessoas p ON p.id = l.pessoa_id
                WHERE l.devolucao IS NULL AND l.retirada >= '2026-11-28'
                """));
        assertThat(semLanterna).hasSize(3);
        assertThat(responder(token, String.join(", ", semLanterna))).bodyJson().extractingPath("$.acertou").isEqualTo(true);

        // Fase 3 (LEFT JOIN): onde o fantasma se mexeu pela primeira vez, sem o vigia na sala?
        assertThat(faseAtual(token)).bodyJson().extractingPath("$.titulo").isEqualTo("Os passos do fantasma");
        List<String> sala = primeiraColuna(consultar(token, """
                SELECT s.sala FROM sensores s
                LEFT JOIN rondas r ON r.sala = s.sala AND s.data_hora BETWEEN r.inicio AND r.fim
                WHERE r.id IS NULL AND s.data_hora >= '2026-11-29'
                ORDER BY s.data_hora LIMIT 1
                """));
        assertThat(responder(token, sala.getFirst())).bodyJson().extractingPath("$.acertou").isEqualTo(true);

        // Fase 4 (INTERSECT): quem está nas três listas?
        assertThat(faseAtual(token)).bodyJson().extractingPath("$.titulo").isEqualTo("Três pistas, um fantasma");
        List<String> fantasma = primeiraColuna(consultar(token, """
                SELECT p.nome FROM lanternas l JOIN pessoas p ON p.id = l.pessoa_id
                WHERE l.devolucao IS NULL AND l.retirada >= '2026-11-28'
                INTERSECT
                SELECT p.nome FROM vendas v JOIN pessoas p ON p.id = v.pessoa_id
                WHERE v.produto LIKE '%ftalocianina%'
                INTERSECT
                SELECT p.nome FROM copistas c JOIN pessoas p ON p.id = c.pessoa_id
                WHERE c.obra = 'A Dama de Azul'
                """));
        assertThat(fantasma).containsExactly("Lúcio Vilela");
        assertThat(responder(token, fantasma.getFirst()))
                .bodyJson().isLenientlyEqualTo("{\"acertou\": true, \"terminou\": true}");

        // Caso 3 resolvido: o epílogo conta quem era o fantasma, e as consultas ficaram nas fases 9 a 12
        assertThat(faseAtual(token)).bodyJson().extractingPath("$.epilogo").asString()
                .startsWith("Caso encerrado! O fantasma é Lúcio Vilela");
        assertThat(registro(token, """
                SELECT string_agg(c.fase::text, ',' ORDER BY c.id) FROM consultas c
                JOIN jogadores j ON j.id = c.jogador_id WHERE j.token_hash = ?
                """))
                .isEqualTo("9,10,11,12");
    }

    @Test
    void oCaso4SoAbreDepoisDoCaso3EVaiAteQuemEnvenenouOChocolate() {
        String token = cadastrar("Agatha Trilhos");
        for (String resposta : List.of("BZ-0001, BZ-0256, BZ-0315, BZ-0777", "Otávio Prates",
                "Diego Fontes, Murilo Tavares, Renata Kobayashi", "Murilo Tavares")) {
            assertThat(responder(token, resposta)).bodyJson().extractingPath("$.acertou").isEqualTo(true);
        }
        assertThat(abrirCaso(token, 2)).hasStatusOk();
        for (String resposta : List.of("Cíntia Moraes", "Juca Pereira",
                "Carla Dutra, Henrique Sá, Osvaldo Brito, Regina Albuquerque", "Regina Albuquerque")) {
            assertThat(responder(token, resposta)).bodyJson().extractingPath("$.acertou").isEqualTo(true);
        }

        // Resolver o caso 2 abre o caso 3, mas ainda não o 4
        assertThat(abrirCaso(token, 4)).hasStatus(HttpStatus.CONFLICT);
        assertThat(abrirCaso(token, 3)).hasStatusOk();
        for (String resposta : List.of("azul ftalocianina", "Iolanda Sarmento, Lúcio Vilela, Norma Valim", "Ateliê",
                "Lúcio Vilela")) {
            assertThat(responder(token, resposta)).bodyJson().extractingPath("$.acertou").isEqualTo(true);
        }
        assertThat(abrirCaso(token, 4)).hasStatusOk();

        // Fase 1 (mesma tabela, dois JOINs): quais convidados estavam a bordo às 22h12?
        assertThat(faseAtual(token)).bodyJson().extractingPath("$.titulo").isEqualTo("A bordo do Expresso");
        List<String> aBordo = primeiraColuna(consultar(token, """
                SELECT p.nome FROM bilhetes b
                JOIN pessoas p ON p.id = b.pessoa_id
                JOIN paradas embarque ON embarque.estacao = b.origem
                JOIN paradas desembarque ON desembarque.estacao = b.destino
                WHERE p.papel = 'convidado'
                  AND embarque.partida <= '2026-12-05 22:12' AND desembarque.chegada >= '2026-12-05 22:12'
                """));
        assertThat(aBordo).hasSize(5);
        assertThat(responder(token, String.join(", ", aBordo)))
                .bodyJson().isLenientlyEqualTo("{\"acertou\": true, \"terminou\": false}");

        // Fase 2 (NOT EXISTS): quem não pagou nada no vagão-restaurante entre a entrega do chocolate e a morte?
        assertThat(faseAtual(token)).bodyJson().extractingPath("$.titulo").isEqualTo("Quem não tem álibi");
        String nomes = aBordo.stream().map(nome -> "'" + nome + "'").reduce((a, b) -> a + ", " + b).orElseThrow();
        // O NOT IN não acha ninguém: quem pagou em dinheiro deixa um NULL na lista
        assertThat(primeiraColuna(consultar(token, """
                SELECT nome FROM pessoas
                WHERE nome IN (%s)
                  AND id NOT IN (SELECT pessoa_id FROM consumos
                                 WHERE data_hora BETWEEN '2026-12-05 21:51:40' AND '2026-12-05 22:12')
                """.formatted(nomes)))).isEmpty();
        List<String> semAlibi = primeiraColuna(consultar(token, """
                SELECT p.nome FROM pessoas p
                WHERE p.nome IN (%s)
                  AND NOT EXISTS (SELECT 1 FROM consumos c WHERE c.pessoa_id = p.id
                                  AND c.data_hora BETWEEN '2026-12-05 21:51:40' AND '2026-12-05 22:12')
                """.formatted(nomes)));
        assertThat(semAlibi).hasSize(3);
        assertThat(responder(token, String.join(", ", semAlibi))).bodyJson().extractingPath("$.acertou").isEqualTo(true);

        // Fase 3 (EXISTS): quais convidados abriram uma cabine diferente da do bilhete?
        assertThat(faseAtual(token)).bodyJson().extractingPath("$.titulo").isEqualTo("Os cartões trocados");
        List<String> trocaram = primeiraColuna(consultar(token, """
                SELECT p.nome FROM pessoas p
                JOIN bilhetes b ON b.pessoa_id = p.id
                WHERE p.papel = 'convidado'
                  AND EXISTS (SELECT 1 FROM fechaduras f WHERE f.pessoa_id = p.id AND f.cabine <> b.cabine)
                """));
        // Só o Rodrigo não basta: a lista precisa estar inteira
        assertThat(responder(token, "Rodrigo Pimenta")).bodyJson().extractingPath("$.acertou").isEqualTo(false);
        assertThat(responder(token, String.join(", ", trocaram))).bodyJson().extractingPath("$.acertou").isEqualTo(true);

        // Fase 4 (self join): quem foi a última pessoa a entrar na cabine vizinha da 7 antes da morte?
        assertThat(faseAtual(token)).bodyJson().extractingPath("$.titulo").isEqualTo("A porta entre as cabines");
        List<String> culpada = primeiraColuna(consultar(token, """
                SELECT p.nome FROM cabines c
                JOIN cabines vizinha ON vizinha.porta_interna = c.porta_interna AND vizinha.numero <> c.numero
                JOIN fechaduras f ON f.cabine = vizinha.numero
                JOIN pessoas p ON p.id = f.pessoa_id
                WHERE c.numero = 7 AND f.data_hora < '2026-12-05 22:12'
                ORDER BY f.data_hora DESC LIMIT 1
                """));
        assertThat(culpada).containsExactly("Celeste Andrade");
        assertThat(responder(token, culpada.getFirst()))
                .bodyJson().isLenientlyEqualTo("{\"acertou\": true, \"terminou\": true}");

        // Caso 4 resolvido: o epílogo conta quem envenenou o chocolate, e as consultas ficaram nas fases 13 a 16
        assertThat(faseAtual(token)).bodyJson().extractingPath("$.epilogo").asString()
                .startsWith("Caso encerrado! Quem matou o Rei do Chocolate foi Celeste Andrade");
        assertThat(registro(token, """
                SELECT string_agg(c.fase::text, ',' ORDER BY c.id) FROM consultas c
                JOIN jogadores j ON j.id = c.jogador_id WHERE j.token_hash = ?
                """))
                .isEqualTo("13,14,14,15,16");
    }

    @Test
    void oCaso5SoAbreDepoisDoCaso4EVaiAteOEscritorEscondido() {
        String token = cadastrar("Neve Fresca");
        for (String resposta : List.of("BZ-0001, BZ-0256, BZ-0315, BZ-0777", "Otávio Prates",
                "Diego Fontes, Murilo Tavares, Renata Kobayashi", "Murilo Tavares")) {
            assertThat(responder(token, resposta)).bodyJson().extractingPath("$.acertou").isEqualTo(true);
        }
        assertThat(abrirCaso(token, 2)).hasStatusOk();
        for (String resposta : List.of("Cíntia Moraes", "Juca Pereira",
                "Carla Dutra, Henrique Sá, Osvaldo Brito, Regina Albuquerque", "Regina Albuquerque")) {
            assertThat(responder(token, resposta)).bodyJson().extractingPath("$.acertou").isEqualTo(true);
        }
        assertThat(abrirCaso(token, 3)).hasStatusOk();
        for (String resposta : List.of("azul ftalocianina", "Iolanda Sarmento, Lúcio Vilela, Norma Valim", "Ateliê",
                "Lúcio Vilela")) {
            assertThat(responder(token, resposta)).bodyJson().extractingPath("$.acertou").isEqualTo(true);
        }

        // Resolver o caso 3 abre o caso 4, mas ainda não o 5
        assertThat(abrirCaso(token, 5)).hasStatus(HttpStatus.CONFLICT);
        assertThat(abrirCaso(token, 4)).hasStatusOk();
        for (String resposta : List.of("Bruno Kessler, Celeste Andrade, Lívia Prado, Rodrigo Pimenta, Vera Matos",
                "Celeste Andrade, Lívia Prado, Rodrigo Pimenta", "Celeste Andrade, Rodrigo Pimenta", "Celeste Andrade")) {
            assertThat(responder(token, resposta)).bodyJson().extractingPath("$.acertou").isEqualTo(true);
        }
        assertThat(abrirCaso(token, 5)).hasStatusOk();

        // Fase 1 (WITH): quem saiu para a neve até meia hora depois do Bento?
        assertThat(faseAtual(token)).bodyJson().extractingPath("$.titulo").isEqualTo("Quem seguiu o Bento");
        List<String> seguiram = primeiraColuna(consultar(token, """
                WITH saida_do_bento AS (
                    SELECT pa.data_hora AS hora FROM passagens pa JOIN pessoas p ON p.id = pa.pessoa_id
                    WHERE p.nome = 'Bento Valadares' AND pa.sentido = 'saída'
                )
                SELECT p.nome FROM passagens pa
                JOIN pessoas p ON p.id = pa.pessoa_id
                JOIN saida_do_bento s ON pa.data_hora > s.hora AND pa.data_hora <= s.hora + INTERVAL '30 minutes'
                WHERE pa.sentido = 'saída'
                """));
        assertThat(seguiram).hasSize(3);
        assertThat(responder(token, String.join(", ", seguiram)))
                .bodyJson().isLenientlyEqualTo("{\"acertou\": true, \"terminou\": false}");

        // Fase 2 (ROW_NUMBER): o WHERE não enxerga o apelido, e a mensagem de erro ensina o caminho do WITH
        assertThat(faseAtual(token)).bodyJson().extractingPath("$.titulo").isEqualTo("A sala que esquentou");
        assertThat(consultar(token, """
                SELECT sala, ROW_NUMBER() OVER (PARTITION BY sala ORDER BY data_hora DESC) AS posicao
                FROM temperaturas WHERE posicao = 1
                """)).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.erro").asString().startsWith("A coluna \"posicao\" é um apelido");
        List<String> quente = primeiraColuna(consultar(token, """
                WITH numeradas AS (
                    SELECT sala, graus, ROW_NUMBER() OVER (PARTITION BY sala ORDER BY data_hora DESC) AS posicao
                    FROM temperaturas WHERE data_hora <= '2026-12-19 07:00'
                )
                SELECT n.sala FROM numeradas n JOIN salas s ON s.nome = n.sala
                WHERE n.posicao = 1 AND s.situacao = 'fechada no inverno' AND n.graus > 15
                """));
        assertThat(quente).containsExactly("Observatório");
        // Sem acento e em minúsculas também vale
        assertThat(responder(token, "observatorio")).bodyJson().extractingPath("$.acertou").isEqualTo(true);

        // Fase 3 (LAG): quem saiu depois que a neve parou de vez e antes das 7h?
        assertThat(faseAtual(token)).bodyJson().extractingPath("$.titulo").isEqualTo("A neve não mente");
        List<String> pegadas = primeiraColuna(consultar(token, """
                WITH medidas AS (
                    SELECT data_hora, altura_cm - LAG(altura_cm) OVER (ORDER BY data_hora) AS nevou FROM neve
                ),
                parou AS (SELECT MAX(data_hora) AS hora FROM medidas WHERE nevou > 0)
                SELECT p.nome FROM passagens pa
                JOIN pessoas p ON p.id = pa.pessoa_id
                JOIN parou ON pa.data_hora > parou.hora
                WHERE pa.sentido = 'saída' AND pa.data_hora < '2026-12-19 07:00'
                """));
        assertThat(pegadas).containsExactly("Anselmo Rocha");
        assertThat(responder(token, pegadas.getFirst())).bodyJson().extractingPath("$.acertou").isEqualTo(true);

        // Fase 4 (várias etapas com WITH): de quem é o aparelho que estava no Observatório quando ele esquentou?
        assertThat(faseAtual(token)).bodyJson().extractingPath("$.titulo").isEqualTo("O aquecedor do Observatório");
        List<String> dono = primeiraColuna(consultar(token, """
                WITH leituras AS (
                    SELECT data_hora, graus,
                           LAG(graus) OVER (ORDER BY data_hora) AS graus_antes,
                           LAG(data_hora) OVER (ORDER BY data_hora) AS hora_antes
                    FROM temperaturas WHERE sala = 'Observatório'
                ),
                esquentou AS (
                    SELECT hora_antes, data_hora FROM leituras WHERE graus > graus_antes ORDER BY data_hora LIMIT 1
                )
                SELECT p.nome FROM conexoes c
                JOIN aparelhos a ON a.codigo = c.aparelho
                JOIN pessoas p ON p.id = a.pessoa_id
                JOIN esquentou e ON c.data_hora > e.hora_antes AND c.data_hora < e.data_hora
                WHERE c.sala = 'Observatório'
                """));
        assertThat(dono).containsExactly("Bento Valadares");
        // O código do celular não é a resposta: a fase pede o nome do dono, e o formato errado não conta como erro
        assertThat(responder(token, "CEL-7316")).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(responder(token, dono.getFirst()))
                .bodyJson().isLenientlyEqualTo("{\"acertou\": true, \"terminou\": true}");

        // Caso 5 resolvido: o epílogo conta que o Bento está vivo, e a campanha inteira vai para o ranking geral
        assertThat(faseAtual(token)).bodyJson().extractingPath("$.epilogo").asString()
                .startsWith("Caso encerrado! O Bento Valadares está vivo.");
        assertThat(registro(token, """
                SELECT string_agg(c.fase::text, ',' ORDER BY c.id) FROM consultas c
                JOIN jogadores j ON j.id = c.jogador_id WHERE j.token_hash = ?
                """))
                .isEqualTo("17,18,18,19,20");
        assertThat(registro(token, """
                SELECT count(*)::text FROM respostas r
                JOIN jogadores j ON j.id = r.jogador_id WHERE j.token_hash = ? AND r.fase BETWEEN 17 AND 20
                """))
                .isEqualTo("4");
        assertThat(mvc.get().uri("/ranking/geral").header("Authorization", "Bearer " + token))
                .bodyJson().isLenientlyEqualTo("{\"voce\": {\"nome\": \"Neve Fresca\", \"casos\": 5}}");
    }

    private List<String> primeiraColuna(MvcTestResult consulta) {
        assertThat(consulta).hasStatusOk();
        return JsonPath.read(corpo(consulta), "$.linhas[*][0]");
    }

    private String registro(String token, String sql) {
        return sistema.sql(sql).params(Sha256.hex(token)).query(String.class).single();
    }

    private static String corpo(MvcTestResult resultado) {
        return new String(resultado.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8);
    }
}
