import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Collator;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;

/**
 * Gera os dados do caso 4, "Morte no Expresso Aurora": a migração V12 do banco
 * do caso, em src/main/resources/db/caso, com as tabelas do schema trem (criadas na V11).
 *
 * <p>Os registros que contam a história são os de
 * docs/planejamento/07-caso-4-morte-no-expresso-aurora.md. O resto são
 * distrações sorteadas com semente fixa: rodar de novo gera exatamente o mesmo
 * arquivo. As regras das distrações ficam aqui e são conferidas pelo teste
 * ResolucaoDoCasoDoTremTests.
 *
 * <p>Para rodar, na raiz do projeto: {@code java ferramentas/GeradorDoCasoDoTrem.java}
 */
public class GeradorDoCasoDoTrem {

    record Pessoa(String nome, String papel) {
    }

    /** Uma estação do trajeto: chegada é null na primeira, e partida é null na última. */
    record Parada(String estacao, LocalDateTime chegada, LocalDateTime partida) {
    }

    /** cabine é null na passagem de poltrona. */
    record Bilhete(String pessoa, String origem, String destino, Integer cabine) {
    }

    /** Um item pago no vagão-restaurante. pessoa é null quando foi pago em dinheiro. */
    record Consumo(String pessoa, String item, LocalDateTime quando) {
    }

    record Pedido(int cabine, String item, LocalDateTime pedidoEm, LocalDateTime entregueEm, String entreguePor) {
    }

    /** Um cartão abrindo a porta de uma cabine. */
    record Abertura(int cabine, String pessoa, LocalDateTime quando) {
    }

    /** A viagem sai de Vila Serena no sábado, 5/12, às 19h, e chega a Porto Dourado no domingo, às 7h. */
    static final LocalDate SABADO = LocalDate.of(2026, 12, 5);
    static final LocalDate DOMINGO = SABADO.plusDays(1);
    static final String VILA_SERENA = "Vila Serena";
    static final String CAMPO_ALEGRE = "Campo Alegre";
    static final String SERRA_AZUL = "Serra Azul";
    static final String RIO_FUNDO = "Rio Fundo";
    static final String PORTO_DOURADO = "Porto Dourado";
    static final List<Parada> PARADAS = List.of(
            new Parada(VILA_SERENA, null, hora("19:00:00")),
            new Parada(CAMPO_ALEGRE, hora("20:40:00"), hora("20:50:00")),
            new Parada(SERRA_AZUL, hora("23:30:00"), hora("23:40:00")),
            new Parada(RIO_FUNDO, hora("02:10:00"), hora("02:15:00")),
            new Parada(PORTO_DOURADO, hora("07:00:00"), null));

    /** O relógio do Augusto quebrou na queda e parou às 22h12. O chocolate chegou à cabine 7 às 21h51min40s. */
    static final LocalDateTime MORTE = hora("22:12:00");
    static final LocalDateTime ENTREGA_DO_CHOCOLATE = hora("21:51:40");

    /** O vagão-restaurante abre das 19h à 1h e das 6h às 6h55. */
    static final List<LocalDateTime[]> RESTAURANTE_ABERTO = List.of(
            new LocalDateTime[] {hora("19:00:00"), hora("01:00:00")},
            new LocalDateTime[] {hora("06:00:00"), hora("06:55:00")});

    static final String AUGUSTO = "Augusto Pimenta";
    static final String CELESTE = "Celeste Andrade";
    static final String RODRIGO = "Rodrigo Pimenta";
    static final String LIVIA = "Lívia Prado";
    static final String VERA = "Vera Matos";
    static final String BRUNO = "Bruno Kessler";
    static final String FAUSTO = "Fausto Lemos";
    static final String HELENA = "Helena Pimenta";
    static final String TOBIAS = "Tobias Ferraz";
    static final String ROSANA = "Rosana Paixão";
    static final String VALDOMIRO = "Valdomiro Teles";
    /** O anfitrião e os convidados: tudo o que eles fazem está escrito à mão, nada é sorteado. */
    static final Set<String> DA_FESTA = Set.of(AUGUSTO, CELESTE, RODRIGO, LIVIA, VERA, BRUNO, FAUSTO, HELENA);
    /** Os quatro passageiros que trocaram de cabine no embarque: os cartões trocaram, os bilhetes não. */
    static final Set<String> TROCARAM_DE_CABINE = Set.of(CELESTE, RODRIGO, "Ernesto Guimarães", "Judite Siqueira");

    /** O cardápio do vagão-restaurante, com o preço em reais. */
    static final Map<String, Integer> CARDAPIO = new LinkedHashMap<>();
    static {
        String[][] itens = {{"Café expresso", "9"}, {"Cappuccino", "14"}, {"Chá de camomila", "12"},
                {"Chá de hortelã", "12"}, {"Água mineral", "6"}, {"Água com gás", "8"}, {"Refrigerante", "9"},
                {"Suco de laranja", "14"}, {"Cerveja", "18"}, {"Vinho tinto (taça)", "32"},
                {"Vinho tinto (garrafa)", "180"}, {"Whisky", "45"}, {"Licor de cacau", "32"},
                {"Sanduíche natural", "28"}, {"Pão de queijo", "15"}, {"Sopa de legumes", "38"},
                {"Salada da casa", "42"}, {"Risoto de cogumelos", "72"}, {"Filé ao molho madeira", "89"},
                {"Torta de limão", "24"}, {"Bombom Aurora (caixa)", "35"}, {"Café da manhã completo", "48"}};
        for (String[] item : itens) {
            CARDAPIO.put(item[0], Integer.valueOf(item[1]));
        }
    }
    static final List<String> DA_NOITE = CARDAPIO.keySet().stream()
            .filter(item -> !item.equals("Vinho tinto (garrafa)") && !item.equals("Café da manhã completo")).toList();
    static final List<String> DA_MANHA = List.of("Café da manhã completo", "Café expresso", "Cappuccino",
            "Pão de queijo", "Suco de laranja", "Água mineral");

    static final Random sorteio = new Random(5_12_2026L);
    static final List<Pessoa> pessoas = new ArrayList<>();
    static final List<Bilhete> bilhetes = new ArrayList<>();
    static final List<Consumo> consumos = new ArrayList<>();
    static final List<Pedido> pedidos = new ArrayList<>();
    static final List<Abertura> aberturas = new ArrayList<>();
    /** A cabine que o cartão de cada passageiro abre: a do bilhete, menos para quem trocou no embarque. */
    static final Map<String, Integer> cartao = new HashMap<>();

    public static void main(String[] args) throws IOException {
        historia();
        passageirosDeFundo();
        consumosDeFundo();
        pedidos();
        arrumacaoDasCamas();
        aberturasDeFundo();
        escrever(Path.of("src/main/resources/db/caso/V12__caso_4_dados_do_trem.sql"));
        System.out.printf("Gerados: %d pessoas, %d bilhetes, %d consumos, %d pedidos e %d aberturas de porta.%n",
                pessoas.size(), bilhetes.size(), consumos.size(), pedidos.size(), aberturas.size());
    }

    // --------------------------------------------------------------- história

    static void historia() {
        // O anfitrião e os convidados da festa dos 40 anos do Bombom Aurora
        pessoa(AUGUSTO, "anfitrião");
        for (String convidado : List.of(CELESTE, RODRIGO, LIVIA, VERA, BRUNO, FAUSTO, HELENA)) {
            pessoa(convidado, "convidado");
        }
        // A tripulação: os comissários dos vagões 2 e 3, a garçonete e o cozinheiro do vagão-restaurante e o chefe
        for (String tripulante : List.of(TOBIAS, ROSANA, "Marta Quintela", "Aurélio Bastos", VALDOMIRO)) {
            pessoa(tripulante, "tripulação");
        }
        // Os passageiros que a história cita: o médico, o vizinho da cabine 11 e o outro par que trocou de cabine
        for (String passageiro : List.of("Otávio Rangel", "Jorge Lacerda", "Ernesto Guimarães", "Judite Siqueira")) {
            pessoa(passageiro, "passageiro");
        }

        // Os bilhetes da festa. A Celeste e o Rodrigo trocaram de cabine no embarque: a Celeste ficou com a 8, ao lado
        // da do Augusto
        bilhete(AUGUSTO, VILA_SERENA, PORTO_DOURADO, 7);
        bilhete(CELESTE, VILA_SERENA, PORTO_DOURADO, 11);
        bilhete(RODRIGO, VILA_SERENA, PORTO_DOURADO, 8);
        bilhete(LIVIA, VILA_SERENA, PORTO_DOURADO, 10);
        bilhete(VERA, VILA_SERENA, PORTO_DOURADO, 9);
        bilhete(BRUNO, CAMPO_ALEGRE, PORTO_DOURADO, 3);      // o rival, que embarcou para conversar sobre negócios
        bilhete(FAUSTO, VILA_SERENA, CAMPO_ALEGRE, null);    // o advogado, de poltrona, só até Campo Alegre
        bilhete(HELENA, SERRA_AZUL, PORTO_DOURADO, 6);       // a filha, que embarcou depois do jantar
        cartao.put(CELESTE, 8);
        cartao.put(RODRIGO, 11);
        // O médico, o vizinho da 11 e um casal de amigos que também trocou de cabine, no vagão 3
        bilhete("Otávio Rangel", VILA_SERENA, PORTO_DOURADO, 4);
        bilhete("Jorge Lacerda", VILA_SERENA, PORTO_DOURADO, 12);
        bilhete("Ernesto Guimarães", VILA_SERENA, PORTO_DOURADO, 15);
        bilhete("Judite Siqueira", VILA_SERENA, PORTO_DOURADO, 16);
        cartao.put("Ernesto Guimarães", 16);
        cartao.put("Judite Siqueira", 15);

        // O que a festa pagou no vagão-restaurante. O jantar foi das 19h30 às 21h30
        consumo(AUGUSTO, "19:41:15", "Vinho tinto (garrafa)");
        consumo(AUGUSTO, "21:18:20", "Licor de cacau");
        consumo(CELESTE, "19:45:20", "Sopa de legumes");
        consumo(CELESTE, "21:10:05", "Chá de camomila");
        consumo(CELESTE, "22:35:40", "Chá de hortelã");          // depois do crime, na frente de todo mundo
        consumo(RODRIGO, "19:52:10", "Filé ao molho madeira");
        consumo(RODRIGO, "21:15:45", "Cerveja");
        consumo(RODRIGO, "22:40:05", "Cerveja");
        consumo(LIVIA, "19:49:30", "Risoto de cogumelos");
        consumo(LIVIA, "21:48:30", "Água com gás");              // depois do pedido do chocolate, antes da entrega
        consumo(VERA, "19:50:55", "Salada da casa");
        consumo(VERA, "21:58:12", "Café expresso");
        consumo(BRUNO, "21:05:20", "Sanduíche natural");
        consumo(BRUNO, "21:55:03", "Whisky");
        consumo(BRUNO, "22:06:41", "Whisky");
        consumo(FAUSTO, "19:20:10", "Café expresso");
        consumo(FAUSTO, "20:05:30", "Água mineral");
        consumo(HELENA, "23:55:20", "Chá de camomila");
        // Pagos em dinheiro, sem nome: um antes da entrega do chocolate e outro entre a entrega e a morte
        consumo(null, "21:47:05", "Café expresso");
        consumo(null, "22:03:17", "Água mineral");

        // As portas das cabines da festa, abertas com o cartão de cada um
        abertura(7, AUGUSTO, "19:06:20");
        abertura(7, AUGUSTO, "21:32:40");     // voltou do jantar; às 21h45 pediu o chocolate
        abertura(8, CELESTE, "19:08:30");
        abertura(8, CELESTE, "21:28:05");     // e esperou na cabine 8, do outro lado da porta interna
        abertura(8, CELESTE, "23:52:40");
        abertura(11, RODRIGO, "19:11:15");
        abertura(11, RODRIGO, "21:40:20");
        abertura(11, RODRIGO, "22:58:45");
        abertura(10, LIVIA, "19:10:05");
        abertura(10, LIVIA, "21:53:10");
        abertura(9, VERA, "19:09:40");
        abertura(9, VERA, "22:19:30");
        abertura(3, BRUNO, "20:54:30");
        abertura(3, BRUNO, "22:25:10");
        abertura(6, HELENA, "23:45:20");
        // Às 6h30, o Tobias bate na cabine 7 para acordar o Augusto. Ninguém responde, e ele abre com o cartão-mestre
        abertura(7, TOBIAS, "06:30:05");
    }

    // ------------------------------------------------------- passageiros

    static final List<String> PRIMEIROS = List.of("Abel", "Alice", "Aline", "Amélia", "Arnaldo", "Beatriz", "Benício",
            "Camila", "Carlos", "Cecília", "Davi", "Denise", "Douglas", "Edgar", "Elisa", "Fabiana", "Félix",
            "Gabriel", "Gilda", "Graça", "Heitor", "Hugo", "Iara", "Igor", "Joana", "Joel", "Larissa", "Leonel",
            "Lúcia", "Marcos", "Mônica", "Natália", "Nicolas", "Olga", "Osmar", "Paula", "Pedro", "Raquel", "Renato",
            "Sílvia", "Sérgio", "Tânia", "Teodoro", "Valéria", "Vicente", "Wagner", "Yasmin", "Zilda");
    static final List<String> SOBRENOMES = List.of("Almeida", "Arruda", "Barros", "Bezerra", "Brandão", "Campos",
            "Cardoso", "Castro", "Correia", "Dantas", "Duarte", "Esteves", "Farias", "Fontes", "Freitas", "Godoy",
            "Jardim", "Lima", "Machado", "Medeiros", "Mendes", "Moura", "Nogueira", "Paiva", "Peixoto", "Queiroz",
            "Rezende", "Rocha", "Sampaio", "Tavares", "Teixeira", "Vasconcelos", "Viana", "Xavier");

    static void passageirosDeFundo() {
        // Nas cabines que sobraram: quem viaja sozinho, os casais (com o mesmo sobrenome) e a cabine 20, que troca de
        // passageiro em Serra Azul
        cabineDeFundo(1, 2, VILA_SERENA, PORTO_DOURADO);
        cabineDeFundo(2, 1, VILA_SERENA, RIO_FUNDO);
        cabineDeFundo(5, 1, CAMPO_ALEGRE, PORTO_DOURADO);
        cabineDeFundo(13, 2, VILA_SERENA, PORTO_DOURADO);
        cabineDeFundo(14, 1, VILA_SERENA, PORTO_DOURADO);
        cabineDeFundo(17, 1, CAMPO_ALEGRE, RIO_FUNDO);
        cabineDeFundo(18, 2, VILA_SERENA, PORTO_DOURADO);
        cabineDeFundo(19, 1, VILA_SERENA, PORTO_DOURADO);
        cabineDeFundo(20, 1, VILA_SERENA, SERRA_AZUL);
        cabineDeFundo(20, 1, SERRA_AZUL, PORTO_DOURADO);
        cabineDeFundo(21, 1, VILA_SERENA, PORTO_DOURADO);
        cabineDeFundo(22, 2, CAMPO_ALEGRE, PORTO_DOURADO);
        cabineDeFundo(23, 1, RIO_FUNDO, PORTO_DOURADO);
        cabineDeFundo(24, 1, VILA_SERENA, PORTO_DOURADO);
        // No vagão 4, de poltrona: 50 pessoas, em trechos curtos e longos
        Object[][] trechos = {{VILA_SERENA, CAMPO_ALEGRE, 6}, {VILA_SERENA, SERRA_AZUL, 6}, {VILA_SERENA, RIO_FUNDO, 5},
                {VILA_SERENA, PORTO_DOURADO, 10}, {CAMPO_ALEGRE, SERRA_AZUL, 4}, {CAMPO_ALEGRE, RIO_FUNDO, 3},
                {CAMPO_ALEGRE, PORTO_DOURADO, 6}, {SERRA_AZUL, RIO_FUNDO, 2}, {SERRA_AZUL, PORTO_DOURADO, 5},
                {RIO_FUNDO, PORTO_DOURADO, 3}};
        for (Object[] trecho : trechos) {
            for (int i = 0; i < (Integer) trecho[2]; i++) {
                bilhete(novaPessoaDeFundo(null), (String) trecho[0], (String) trecho[1], null);
            }
        }
    }

    /** Um ou dois passageiros na mesma cabine. O casal tem o mesmo sobrenome. */
    static void cabineDeFundo(int cabine, int quantos, String origem, String destino) {
        String primeiro = novaPessoaDeFundo(null);
        bilhete(primeiro, origem, destino, cabine);
        if (quantos == 2) {
            bilhete(novaPessoaDeFundo(primeiro.substring(primeiro.indexOf(' ') + 1)), origem, destino, cabine);
        }
    }

    static String novaPessoaDeFundo(String sobrenome) {
        while (true) {
            String nome = PRIMEIROS.get(sorteio.nextInt(PRIMEIROS.size())) + " "
                    + (sobrenome != null ? sobrenome : SOBRENOMES.get(sorteio.nextInt(SOBRENOMES.size())));
            if (pessoas.stream().noneMatch(p -> p.nome().equals(nome))) {
                pessoa(nome, "passageiro");
                return nome;
            }
        }
    }

    static void pessoa(String nome, String papel) {
        if (pessoas.stream().anyMatch(p -> p.nome().equals(nome))) {
            throw new IllegalStateException("Nome repetido: " + nome);
        }
        pessoas.add(new Pessoa(nome, papel));
    }

    static void bilhete(String pessoa, String origem, String destino, Integer cabine) {
        bilhetes.add(new Bilhete(pessoa, origem, destino, cabine));
        if (cabine != null) {
            cartao.put(pessoa, cabine);
        }
    }

    // --------------------------------------------------------------- consumos

    static void consumosDeFundo() {
        // Quem não é da festa paga de nada a três itens, sempre a bordo e com o restaurante aberto
        for (Bilhete bilhete : bilhetes) {
            if (DA_FESTA.contains(bilhete.pessoa())) {
                continue;
            }
            int quantos = sorteio.nextInt(bilhete.cabine() == null ? 3 : 4);
            for (int i = 0; i < quantos; i++) {
                LocalDateTime quando = horaNoRestaurante(embarque(bilhete).plusMinutes(5),
                        desembarque(bilhete).minusMinutes(10));
                if (quando != null) {
                    consumos.add(new Consumo(bilhete.pessoa(), itemDaHora(quando), quando));
                }
            }
        }
        // Mais dez pagos em dinheiro, sem nome, a qualquer hora
        for (int i = 0; i < 10; i++) {
            LocalDateTime quando = horaNoRestaurante(hora("19:00:00"), hora("07:00:00"));
            consumos.add(new Consumo(null, itemDaHora(quando), quando));
        }
    }

    static String itemDaHora(LocalDateTime quando) {
        List<String> itens = quando.isBefore(RESTAURANTE_ABERTO.get(1)[0]) ? DA_NOITE : DA_MANHA;
        return itens.get(sorteio.nextInt(itens.size()));
    }

    /** Um horário sorteado entre de e ate com o restaurante aberto, ou null se não há nenhum. */
    static LocalDateTime horaNoRestaurante(LocalDateTime de, LocalDateTime ate) {
        List<LocalDateTime[]> trechos = new ArrayList<>();
        for (LocalDateTime[] aberto : RESTAURANTE_ABERTO) {
            LocalDateTime inicio = de.isAfter(aberto[0]) ? de : aberto[0];
            LocalDateTime fim = ate.isBefore(aberto[1]) ? ate : aberto[1];
            if (inicio.isBefore(fim)) {
                trechos.add(new LocalDateTime[] {inicio, fim});
            }
        }
        if (trechos.isEmpty()) {
            return null;
        }
        int total = trechos.stream().mapToInt(t -> segundos(t[0], t[1])).sum();
        int sorteado = sorteio.nextInt(total);
        for (LocalDateTime[] trecho : trechos) {
            if (sorteado < segundos(trecho[0], trecho[1])) {
                return trecho[0].plusSeconds(sorteado);
            }
            sorteado -= segundos(trecho[0], trecho[1]);
        }
        throw new IllegalStateException("Sorteio fora dos trechos");
    }

    static void consumo(String pessoa, String hora, String item) {
        consumos.add(new Consumo(pessoa, item, hora(hora)));
    }

    // ---------------------------------------------------------------- pedidos

    static void pedidos() {
        // Vagão 2, levados pelo Tobias. O Augusto tomou o primeiro gole do chocolate na frente dele
        pedido(7, "Chocolate quente", "21:45:10", "21:51:40", TOBIAS);
        pedido(10, "Chá de hortelã", "22:05:30", "22:11:20", TOBIAS);
        pedido(9, "Água mineral", "22:16:40", "22:24:05", TOBIAS);
        pedido(4, "Chá de camomila", "22:28:00", "22:34:10", TOBIAS);
        pedido(1, "Champanhe (meia garrafa)", "22:40:15", "22:47:30", TOBIAS);
        pedido(3, "Travesseiro extra", "23:05:00", "23:12:40", TOBIAS);
        pedido(1, "Café da manhã", "23:10:00", "06:05:20", TOBIAS);
        pedido(12, "Água mineral", "23:30:00", "23:36:20", TOBIAS);
        pedido(8, "Café da manhã", "23:53:30", "06:20:25", TOBIAS);
        // Vagão 3, levados pela Rosana
        pedido(18, "Biscoitos amanteigados", "21:58:00", "22:06:30", ROSANA);
        pedido(14, "Café da manhã", "22:15:00", "06:10:15", ROSANA);
        pedido(13, "Chocolate quente", "22:40:00", "22:47:10", ROSANA);
        pedido(24, "Café da manhã", "22:50:00", "06:25:40", ROSANA);
        pedido(21, "Água mineral", "23:20:00", "23:26:35", ROSANA);
        pedido(22, "Cobertor extra", "00:12:00", "00:19:05", ROSANA);
    }

    /** O comissário bate e entra com o cartão-mestre: a porta abre 15 segundos antes da entrega. */
    static void pedido(int cabine, String item, String pedidoEm, String entregueEm, String comissario) {
        pedidos.add(new Pedido(cabine, item, hora(pedidoEm), hora(entregueEm), comissario));
        aberturas.add(new Abertura(cabine, comissario, hora(entregueEm).minusSeconds(15)));
    }

    // ------------------------------------------------------------- fechaduras

    /** Enquanto os passageiros jantam, os comissários arrumam as camas, uma cabine a cada três minutos. */
    static void arrumacaoDasCamas() {
        for (int cabine = 1; cabine <= 24; cabine++) {
            boolean doVagao2 = cabine <= 12;
            LocalDateTime inicio = doVagao2 ? hora("19:39:00") : hora("19:42:00");
            int ordem = doVagao2 ? cabine : cabine - 12;
            aberturas.add(new Abertura(cabine, doVagao2 ? TOBIAS : ROSANA,
                    inicio.plusMinutes(3L * ordem).plusSeconds(sorteio.nextInt(41))));
        }
    }

    static void aberturasDeFundo() {
        for (Bilhete bilhete : bilhetes) {
            if (bilhete.cabine() == null || DA_FESTA.contains(bilhete.pessoa())) {
                continue;
            }
            int cabine = cartao.get(bilhete.pessoa());
            // Logo depois do embarque, para deixar a bagagem
            abertura(cabine, bilhete.pessoa(), embarque(bilhete).plusSeconds(120 + sorteio.nextInt(600)));
            // Mais uma ou duas vezes, até meia-noite e meia: voltando do restaurante ou indo dormir
            LocalDateTime de = embarque(bilhete).plusMinutes(30);
            LocalDateTime ate = desembarque(bilhete).minusMinutes(15).isBefore(hora("00:30:00"))
                    ? desembarque(bilhete).minusMinutes(15) : hora("00:30:00");
            int vezes = 1 + sorteio.nextInt(2);
            for (int i = 0; i < vezes && de.isBefore(ate); i++) {
                abertura(cabine, bilhete.pessoa(), sortearEntre(de, ate));
            }
            // E metade de quem vai até Porto Dourado volta do café da manhã. A cabine 19 não: perdeu o cartão
            if (bilhete.destino().equals(PORTO_DOURADO) && cabine != 19 && sorteio.nextBoolean()) {
                abertura(cabine, bilhete.pessoa(), sortearEntre(hora("06:05:00"), hora("06:50:00")));
            }
        }
        // O passageiro da cabine 19 perdeu o cartão no vagão-restaurante, e o chefe do trem abriu a porta para ele
        abertura(19, VALDOMIRO, "01:12:40");
    }

    static void abertura(int cabine, String pessoa, String hora) {
        abertura(cabine, pessoa, hora(hora));
    }

    static void abertura(int cabine, String pessoa, LocalDateTime quando) {
        aberturas.add(new Abertura(cabine, pessoa, quando));
    }

    // ---------------------------------------------------------------- tempo

    /** As horas da noite são do sábado; as da madrugada e da manhã, do domingo. */
    static LocalDateTime hora(String hora) {
        LocalTime horario = LocalTime.parse(hora);
        return (horario.isBefore(LocalTime.NOON) ? DOMINGO : SABADO).atTime(horario);
    }

    static Parada parada(String estacao) {
        return PARADAS.stream().filter(p -> p.estacao().equals(estacao)).findFirst().orElseThrow();
    }

    static LocalDateTime embarque(Bilhete bilhete) {
        return parada(bilhete.origem()).partida();
    }

    static LocalDateTime desembarque(Bilhete bilhete) {
        return parada(bilhete.destino()).chegada();
    }

    static boolean aBordo(Bilhete bilhete, LocalDateTime quando) {
        return !quando.isBefore(embarque(bilhete)) && !quando.isAfter(desembarque(bilhete));
    }

    static int segundos(LocalDateTime de, LocalDateTime ate) {
        return (int) Duration.between(de, ate).getSeconds();
    }

    static LocalDateTime sortearEntre(LocalDateTime de, LocalDateTime ate) {
        return de.plusSeconds(sorteio.nextInt(segundos(de, ate) + 1));
    }

    // --------------------------------------------------------------- arquivos

    static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    static void escrever(Path arquivo) throws IOException {
        Collator ordemAlfabetica = Collator.getInstance(Locale.forLanguageTag("pt-BR"));
        pessoas.sort(Comparator.comparing(Pessoa::nome, ordemAlfabetica));
        Map<String, Integer> idDaPessoa = new HashMap<>();
        for (int i = 0; i < pessoas.size(); i++) {
            idDaPessoa.put(pessoas.get(i).nome(), i + 1);
        }
        // Os bilhetes na ordem do embarque; em cada estação, as cabines primeiro e as poltronas depois
        bilhetes.sort(Comparator.comparing(GeradorDoCasoDoTrem::embarque)
                .thenComparing(b -> b.cabine() == null ? 99 : b.cabine())
                .thenComparing(Bilhete::pessoa, ordemAlfabetica));
        consumos.sort(Comparator.comparing(Consumo::quando).thenComparing(c -> c.pessoa() == null ? "" : c.pessoa()));
        pedidos.sort(Comparator.comparing(Pedido::pedidoEm));
        aberturas.sort(Comparator.comparing(Abertura::quando).thenComparing(Abertura::cabine));
        conferir();

        StringBuilder sql = new StringBuilder("""
                -- Gerado por ferramentas/GeradorDoCasoDoTrem.java. Não edite à mão:
                -- mude o gerador e rode de novo (veja o README).
                """);
        inserir(sql, "trem.paradas (estacao, chegada, partida)", PARADAS,
                p -> List.of(texto(p.estacao()), dataHora(p.chegada()), dataHora(p.partida())));
        List<Integer> numeros = new ArrayList<>();
        for (int numero = 1; numero <= 24; numero++) {
            numeros.add(numero);
        }
        inserir(sql, "trem.cabines (numero, vagao, porta_interna)", numeros,
                n -> List.of(String.valueOf(n), n <= 12 ? "2" : "3", texto("P" + (n + 1) / 2)));
        inserir(sql, "trem.pessoas (id, nome, papel)", pessoas,
                p -> List.of(String.valueOf(idDaPessoa.get(p.nome())), texto(p.nome()), texto(p.papel())));
        inserir(sql, "trem.bilhetes (pessoa_id, origem, destino, cabine)", bilhetes,
                b -> List.of(String.valueOf(idDaPessoa.get(b.pessoa())), texto(b.origem()), texto(b.destino()),
                        b.cabine() == null ? "NULL" : String.valueOf(b.cabine())));
        inserir(sql, "trem.consumos (pessoa_id, item, valor, data_hora)", consumos,
                c -> List.of(c.pessoa() == null ? "NULL" : String.valueOf(idDaPessoa.get(c.pessoa())), texto(c.item()),
                        CARDAPIO.get(c.item()) + ".00", dataHora(c.quando())));
        inserir(sql, "trem.pedidos (cabine, item, pedido_em, entregue_em, entregue_por)", pedidos,
                p -> List.of(String.valueOf(p.cabine()), texto(p.item()), dataHora(p.pedidoEm()),
                        dataHora(p.entregueEm()), String.valueOf(idDaPessoa.get(p.entreguePor()))));
        inserir(sql, "trem.fechaduras (cabine, pessoa_id, data_hora)", aberturas,
                a -> List.of(String.valueOf(a.cabine()), String.valueOf(idDaPessoa.get(a.pessoa())),
                        dataHora(a.quando())));
        Files.writeString(arquivo, sql);
    }

    /** As regras que a história precisa: se o sorteio quebrar alguma, o gerador para antes de escrever. */
    static void conferir() {
        Map<String, Bilhete> bilheteDe = new HashMap<>();
        for (Bilhete bilhete : bilhetes) {
            if (bilheteDe.put(bilhete.pessoa(), bilhete) != null) {
                throw new IllegalStateException("Duas passagens para " + bilhete.pessoa());
            }
        }
        // 1. Cada consumo é pago com o restaurante aberto e, quando tem nome, por alguém a bordo
        for (Consumo consumo : consumos) {
            if (RESTAURANTE_ABERTO.stream().noneMatch(aberto -> !consumo.quando().isBefore(aberto[0])
                    && !consumo.quando().isAfter(aberto[1]))) {
                throw new IllegalStateException("Consumo com o restaurante fechado: " + consumo);
            }
            if (consumo.pessoa() != null && !aBordo(bilheteDe.get(consumo.pessoa()), consumo.quando())) {
                throw new IllegalStateException("Consumo de quem não estava a bordo: " + consumo);
            }
            if (!CARDAPIO.containsKey(consumo.item())) {
                throw new IllegalStateException("Item fora do cardápio: " + consumo);
            }
        }
        // 2. Cada passageiro só abre a cabine do próprio cartão, e só a bordo. Os comissários, só as do próprio
        //    vagão; o chefe do trem, só a 19. Nada depois da chegada a Porto Dourado
        for (Abertura abertura : aberturas) {
            Bilhete bilhete = bilheteDe.get(abertura.pessoa());
            boolean podia = switch (abertura.pessoa()) {
                case TOBIAS -> abertura.cabine() <= 12;
                case ROSANA -> abertura.cabine() > 12;
                case VALDOMIRO -> abertura.cabine() == 19;
                default -> bilhete != null && Integer.valueOf(abertura.cabine()).equals(cartao.get(abertura.pessoa()))
                        && aBordo(bilhete, abertura.quando());
            };
            if (!podia || abertura.quando().isAfter(hora("07:00:00"))) {
                throw new IllegalStateException("Abertura que não podia acontecer: " + abertura);
            }
        }
        // 3. Só quatro passageiros abrem uma cabine diferente da do bilhete: os que trocaram no embarque
        Set<String> trocados = new HashSet<>();
        for (Abertura abertura : aberturas) {
            Bilhete bilhete = bilheteDe.get(abertura.pessoa());
            if (bilhete != null && !Integer.valueOf(abertura.cabine()).equals(bilhete.cabine())) {
                trocados.add(abertura.pessoa());
            }
        }
        if (!trocados.equals(TROCARAM_DE_CABINE)) {
            throw new IllegalStateException("Quem abriu uma cabine diferente da do bilhete: " + trocados);
        }
        // 4. A cabine 7 só foi aberta pelo Augusto e pelo Tobias; a 8, só pela Celeste e pelo Tobias
        for (Abertura abertura : aberturas) {
            if (abertura.cabine() == 7 && !Set.of(AUGUSTO, TOBIAS).contains(abertura.pessoa())
                    || abertura.cabine() == 8 && !Set.of(CELESTE, TOBIAS).contains(abertura.pessoa())) {
                throw new IllegalStateException("Abertura fora da história: " + abertura);
            }
        }
        // 5. Nada do Augusto depois da morte
        if (consumos.stream().anyMatch(c -> AUGUSTO.equals(c.pessoa()) && c.quando().isAfter(MORTE))
                || aberturas.stream().anyMatch(a -> a.pessoa().equals(AUGUSTO) && a.quando().isAfter(MORTE))) {
            throw new IllegalStateException("O Augusto fez alguma coisa depois das 22h12");
        }
        // 6. Cada pedido é de uma cabine com alguém a bordo, do pedido até a entrega
        for (Pedido pedido : pedidos) {
            boolean temAlguem = bilhetes.stream().anyMatch(b -> b.cabine() != null
                    && cartao.get(b.pessoa()).equals(pedido.cabine()) && aBordo(b, pedido.pedidoEm())
                    && aBordo(b, pedido.entregueEm()));
            if (!temAlguem) {
                throw new IllegalStateException("Pedido de uma cabine vazia: " + pedido);
            }
        }
        // 7. Entre a entrega do chocolate e a morte, alguém pagou em dinheiro: o NOT IN não acha ninguém
        if (consumos.stream().noneMatch(c -> c.pessoa() == null && !c.quando().isBefore(ENTREGA_DO_CHOCOLATE)
                && !c.quando().isAfter(MORTE))) {
            throw new IllegalStateException("Nenhum consumo em dinheiro entre a entrega e a morte");
        }
    }

    static <T> void inserir(StringBuilder sql, String tabela, List<T> linhas, Function<T, List<String>> valores) {
        for (int inicio = 0; inicio < linhas.size(); inicio += 500) {
            List<T> bloco = linhas.subList(inicio, Math.min(inicio + 500, linhas.size()));
            sql.append("\nINSERT INTO ").append(tabela).append(" VALUES\n");
            for (int i = 0; i < bloco.size(); i++) {
                sql.append("    (").append(String.join(", ", valores.apply(bloco.get(i))))
                        .append(i < bloco.size() - 1 ? "),\n" : ");\n");
            }
        }
    }

    static String dataHora(LocalDateTime valor) {
        return valor == null ? "NULL" : texto(DATA_HORA.format(valor));
    }

    static String texto(String valor) {
        return "'" + valor.replace("'", "''") + "'";
    }
}
