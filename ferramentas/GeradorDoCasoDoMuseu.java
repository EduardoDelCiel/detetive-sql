import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Collator;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;

/**
 * Gera os dados do caso 3, "O Fantasma do Museu": a migração V10 do banco do
 * caso, em src/main/resources/db/caso, com as tabelas do schema museu (criadas na V9).
 *
 * <p>Os registros que contam a história são os de
 * docs/planejamento/06-caso-3-o-fantasma-do-museu.md. O resto são distrações
 * sorteadas com semente fixa: rodar de novo gera exatamente o mesmo arquivo. As
 * regras das distrações ficam aqui e são conferidas pelo teste
 * ResolucaoDoCasoDoMuseuTests.
 *
 * <p>Para rodar, na raiz do projeto: {@code java ferramentas/GeradorDoCasoDoMuseu.java}
 */
public class GeradorDoCasoDoMuseu {

    record Pessoa(String nome, String papel) {
    }

    record Amostra(String obra, LocalDate data, String parte, String pigmento) {
    }

    record Emprestimo(int lanterna, String pessoa, LocalDateTime retirada, LocalDateTime devolucao) {
    }

    record Movimento(String sala, LocalDateTime quando) {
    }

    record Ronda(String vigia, String sala, LocalDateTime inicio, LocalDateTime fim) {
    }

    record Venda(String pessoa, String produto, int quantidade, LocalDateTime quando) {
    }

    record Copista(String pessoa, String obra, LocalDate inicio, LocalDate fim) {
    }

    /** A Noite das Lendas: todo sábado de novembro, das 19h às 22h, com o museu no escuro. */
    static final List<LocalDate> SABADOS = List.of(LocalDate.of(2026, 11, 7), LocalDate.of(2026, 11, 14),
            LocalDate.of(2026, 11, 21), LocalDate.of(2026, 11, 28));
    static final LocalDate SABADO_DO_CRIME = LocalDate.of(2026, 11, 28);
    /** Domingo: a perita analisou o quadro hoje cedo, e a investigação começa às 11h30. */
    static final LocalDate HOJE = LocalDate.of(2026, 11, 29);
    /** As noites com o alarme ligado: das 22h30 do dia da lista até as 6h58 do dia seguinte. */
    static final List<LocalDate> NOITES = List.of(LocalDate.of(2026, 11, 26), LocalDate.of(2026, 11, 27),
            SABADO_DO_CRIME);
    static final LocalTime ALARME_LIGADO = LocalTime.of(22, 30);
    static final LocalTime ALARME_DESLIGADO = LocalTime.of(6, 58);

    static final String DAMA = "A Dama de Azul";
    static final String BARAO = "Retrato do Barão";
    static final String PORTO = "Vista do Porto";
    static final String ROMAS = "Natureza-morta com Romãs";
    static final String BAILE = "O Baile de 1889";
    static final String VIGIA = "Ademar Souto";
    static final String VIGIA_DE_QUINTA = "Nilton Barcelos";
    static final String FTALOCIANINA = "Tinta a óleo azul ftalocianina (tubo 37 ml)";

    /** A ronda do vigia: as salas na ordem em que ele passa, e quanto tempo fica em cada uma (em segundos). */
    static final List<String> SALAS_DA_RONDA = List.of("Hall", "Salão de Baile", "Sala dos Retratos", "Biblioteca",
            "Capela", "Escadaria", "Corredor", "Sala Azul", "Ateliê", "Loja", "Café");
    static final List<Integer> SEGUNDOS_POR_SALA = List.of(90, 120, 90, 90, 60, 60, 90, 120, 120, 90, 90);

    static final Random sorteio = new Random(28_11_2026L);
    static final List<Pessoa> pessoas = new ArrayList<>();
    static final List<Amostra> amostras = new ArrayList<>();
    static final List<Emprestimo> emprestimos = new ArrayList<>();
    static final List<Movimento> movimentos = new ArrayList<>();
    static final List<Ronda> rondas = new ArrayList<>();
    static final List<Venda> vendas = new ArrayList<>();
    static final List<Copista> copistas = new ArrayList<>();

    /** Os visitantes de fundo da Noite das Lendas e os clientes de fundo da Casa das Tintas. */
    static final List<String> visitantes = new ArrayList<>();
    static final List<String> clientes = new ArrayList<>();

    public static void main(String[] args) throws IOException {
        pessoasDaHistoria();
        pessoasDeFundo();
        amostras();
        lanternas();
        rondasESensores();
        vendas();
        copistas();
        escrever(Path.of("src/main/resources/db/caso/V10__caso_3_dados_do_museu.sql"));
        System.out.printf("Gerados: %d pessoas, %d amostras, %d empréstimos de lanterna, %d movimentos, %d rondas,"
                + " %d vendas e %d copistas.%n", pessoas.size(), amostras.size(), emprestimos.size(), movimentos.size(),
                rondas.size(), vendas.size(), copistas.size());
    }

    // ---------------------------------------------------------------- pessoas

    static void pessoasDaHistoria() {
        // O crime
        pessoa("Lúcio Vilela", "copista");          // o fantasma
        pessoa("Ademar Souto", "funcionário");      // o vigia que viu o fantasma
        pessoa("Glória Assunção", "funcionário");   // a restauradora, dona do Ateliê
        pessoa("Matilde Aragão", "funcionário");    // a diretora
        // As três listas da fase 4: cada um está em duas, só o fantasma está nas três
        pessoa("Norma Valim", "público");           // não devolveu a lanterna e comprou o azul, mas não é copista
        pessoa("Iolanda Sarmento", "copista");      // não devolveu a lanterna e copia a Dama, mas com azul-da-prússia
        pessoa("Gaspar Moreno", "copista");         // copia a Dama e comprou o azul, mas devolveu a lanterna
        pessoa("Wilma Teodoro", "copista");         // copiou a Dama em 2025
        // Lanternas que não voltaram nos outros sábados
        pessoa("Edmundo Saldanha", "público");
        pessoa("Vânia Calado", "público");
        pessoa("Rômulo Bastião", "público");
        // Os outros clientes que compraram azul ftalocianina
        pessoa("Plínio Werneck", "público");
        pessoa("Selma Dorneles", "público");
        pessoa("Túlio Gusmão", "público");
        // Os outros copistas
        for (String copista : List.of("Afonso Quaresma", "Berenice Galvão", "Ítalo Menezes", "Clóvis Brandt",
                "Marisa Lobato")) {
            pessoa(copista, "copista");
        }
        // A equipe do museu e a imprensa
        for (String funcionario : List.of("Nilton Barcelos", "Olímpia Barreto", "Dalila Torquato", "Jair Castilho",
                "Rosa Figueira", "Benedito Guerra")) {
            pessoa(funcionario, "funcionário");
        }
        pessoa("Cíntia Moraes", "imprensa");
        pessoa("Rogério Lins", "imprensa");
    }

    static final List<String> PRIMEIROS = List.of("Adriana", "Amanda", "Ângela", "Antônio", "Bárbara", "Breno",
            "Cláudio", "Cristiano", "Dirce", "Diogo", "Emílio", "Estela", "Fausto", "Flávia", "Geraldo", "Glauco",
            "Hortênsia", "Inácio", "Ivo", "Jussara", "Kátia", "Laércio", "Lígia", "Moacir", "Mirela", "Nair",
            "Nélson", "Odete", "Orlando", "Pietra", "Quitéria", "Raimundo", "Reinaldo", "Sueli", "Tadeu", "Úrsula",
            "Valdir", "Vera", "Wanda", "Yuri", "Zélia", "Caetano", "Leda", "Matias");
    static final List<String> SOBRENOMES = List.of("Barreira", "Cavalcanti", "Coimbra", "Damasceno", "Espíndola",
            "Falcão", "Garcia", "Honório", "Ibiapina", "Leite", "Linhares", "Magalhães", "Meireles", "Nascimento",
            "Noronha", "Ornelas", "Pimentel", "Prestes", "Quadros", "Rabelo", "Sardinha", "Tenório", "Toscano",
            "Valença", "Ventura", "Zago", "Estrela", "Bragança", "Paranhos", "Lustosa", "Macieira");

    static void pessoasDeFundo() {
        while (visitantes.size() < 110) {
            visitantes.add(novaPessoaDeFundo());
        }
        // Quem só aparece nas vendas da Casa das Tintas
        while (clientes.size() < 22) {
            clientes.add(novaPessoaDeFundo());
        }
    }

    static String novaPessoaDeFundo() {
        while (true) {
            String nome = PRIMEIROS.get(sorteio.nextInt(PRIMEIROS.size())) + " "
                    + SOBRENOMES.get(sorteio.nextInt(SOBRENOMES.size()));
            if (pessoas.stream().noneMatch(p -> p.nome().equals(nome))) {
                pessoa(nome, "público");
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

    // --------------------------------------------------------------- amostras

    static void amostras() {
        // Março de 2019: a restauração da Dama de Azul (1887) e do Retrato do Barão (1885), com a análise das tintas
        LocalDate restauracao = LocalDate.of(2019, 3, 12);
        damaDeAzul(restauracao, "azul-da-prússia");
        retratoDoBarao(restauracao.plusDays(1));
        // Hoje cedo: a vistoria anual do seguro. O quadro da parede tem um azul que não existia em 1887
        damaDeAzul(HOJE, "azul ftalocianina");
        retratoDoBarao(HOJE);
        // A Vista do Porto chegou em 2024 e é analisada pela primeira vez: os pigmentos dela não estão em 2019
        for (String[] amostra : new String[][] {{"céu", "azul cerúleo"}, {"mar", "azul ultramar"},
                {"ondas", "branco de zinco"}, {"barcos", "amarelo de cádmio"}, {"árvores", "verde viridiana"},
                {"telhados", "vermelhão"}, {"nuvens", "branco de zinco"}, {"assinatura", "preto de marfim"}}) {
            amostras.add(new Amostra(PORTO, HOJE, amostra[0], amostra[1]));
        }
    }

    /** As 14 amostras da Dama de Azul: o quadro de 2019 e o da parede hoje só mudam no azul do vestido e da fita. */
    static void damaDeAzul(LocalDate data, String azul) {
        for (String[] amostra : new String[][] {{"vestido (corpete)", azul}, {"vestido (saia)", azul},
                {"vestido (manga)", azul}, {"fita do cabelo", azul}, {"rosto", "branco de chumbo"},
                {"bochechas", "vermelhão"}, {"lábios", "vermelhão"}, {"cabelo", "preto de marfim"},
                {"cabelo (brilho)", "terra de siena"}, {"colar", "amarelo-ocre"}, {"rosas", "carmim"},
                {"fundo", "verde-terra"}, {"cortina", "terra de siena"}, {"assinatura", "preto de marfim"}}) {
            amostras.add(new Amostra(DAMA, data, amostra[0], amostra[1]));
        }
    }

    static void retratoDoBarao(LocalDate data) {
        for (String[] amostra : new String[][] {{"casaco", "preto de marfim"}, {"colete", "azul-da-prússia"},
                {"rosto", "branco de chumbo"}, {"rosto (sombra)", "vermelhão"}, {"medalha", "amarelo-ocre"},
                {"fundo", "terra de sombra"}, {"poltrona", "carmim"}, {"assinatura", "preto de marfim"}}) {
            amostras.add(new Amostra(BARAO, data, amostra[0], amostra[1]));
        }
    }

    // -------------------------------------------------------------- lanternas

    static void lanternas() {
        // As lanternas que não voltaram saem do sorteio dos sábados seguintes
        Set<Integer> perdidas = new HashSet<>();
        for (LocalDate sabado : SABADOS) {
            List<Emprestimo> daNoite = new ArrayList<>();
            // Quem está na história, com a lanterna escrita à mão
            if (sabado.getDayOfMonth() == 7) {
                daNoite.add(emprestimo(53, "Edmundo Saldanha", sabado, "18:49:20", null));     // levou de lembrança
                daNoite.add(emprestimo(30, "Rogério Lins", sabado, "18:41:05", "21:58:40"));
            } else if (sabado.getDayOfMonth() == 14) {
                daNoite.add(emprestimo(19, "Vânia Calado", sabado, "18:53:42", null));
                daNoite.add(emprestimo(37, "Lúcio Vilela", sabado, "18:57:15", "21:56:02"));  // conhecendo o caminho
            } else if (sabado.getDayOfMonth() == 21) {
                daNoite.add(emprestimo(44, "Rômulo Bastião", sabado, "19:02:11", null));
                daNoite.add(emprestimo(8, "Gaspar Moreno", sabado, "18:45:30", "21:49:15"));
                daNoite.add(emprestimo(27, "Norma Valim", sabado, "18:50:48", "21:47:33"));
            } else {
                // O sábado do crime: três lanternas não voltam
                daNoite.add(emprestimo(37, "Lúcio Vilela", sabado, "18:52:10", null));        // o fantasma
                daNoite.add(emprestimo(12, "Norma Valim", sabado, "18:47:33", null));         // levou de lembrança
                daNoite.add(emprestimo(25, "Iolanda Sarmento", sabado, "18:58:40", null));    // na mochila do filho
                daNoite.add(emprestimo(8, "Gaspar Moreno", sabado, "18:55:02", "21:52:18"));
                daNoite.add(emprestimo(41, "Cíntia Moraes", sabado, "18:44:00", "22:03:30")); // a última foto da noite
                daNoite.add(emprestimo(15, "Afonso Quaresma", sabado, "19:05:27", "21:44:51"));
            }
            Set<Integer> usadas = new HashSet<>();
            Set<String> naNoite = new HashSet<>();
            for (Emprestimo emprestimo : daNoite) {
                usadas.add(emprestimo.lanterna());
                naNoite.add(emprestimo.pessoa());
            }
            // O público de fundo: de 38 a 44 pessoas por noite, todas devolvem a lanterna
            int quantas = 38 + sorteio.nextInt(7);
            int sorteadas = 0;
            while (sorteadas < quantas) {
                String pessoa = visitantes.get(sorteio.nextInt(visitantes.size()));
                if (!naNoite.add(pessoa)) {
                    continue;
                }
                int lanterna;
                do {
                    lanterna = 1 + sorteio.nextInt(60);
                } while (usadas.contains(lanterna) || perdidas.contains(lanterna));
                usadas.add(lanterna);
                LocalDateTime retirada = sabado.atTime(18, 40).plusSeconds(sorteio.nextInt(30 * 60));
                LocalDateTime devolucao = sorteio.nextInt(10) < 8
                        ? sabado.atTime(21, 40).plusSeconds(sorteio.nextInt(20 * 60))
                        : sabado.atTime(20, 30).plusSeconds(sorteio.nextInt(69 * 60));
                daNoite.add(new Emprestimo(lanterna, pessoa, retirada, devolucao));
                sorteadas++;
            }
            for (Emprestimo emprestimo : daNoite) {
                if (perdidas.contains(emprestimo.lanterna())) {
                    throw new IllegalStateException("Lanterna perdida emprestada de novo: " + emprestimo);
                }
                if (emprestimo.devolucao() == null) {
                    perdidas.add(emprestimo.lanterna());
                }
            }
            emprestimos.addAll(daNoite);
        }
    }

    static Emprestimo emprestimo(int lanterna, String pessoa, LocalDate dia, String retirada, String devolucao) {
        return new Emprestimo(lanterna, pessoa, dia.atTime(LocalTime.parse(retirada)),
                devolucao == null ? null : dia.atTime(LocalTime.parse(devolucao)));
    }

    // ------------------------------------------------------ rondas e sensores

    static void rondasESensores() {
        for (LocalDate noite : NOITES) {
            String vigia = noite.getDayOfWeek() == DayOfWeek.THURSDAY ? VIGIA_DE_QUINTA : VIGIA;
            boolean doCrime = noite.equals(SABADO_DO_CRIME);
            // Uma ronda por hora, das 23h às 6h. Na noite do crime, a ronda das 2h para no Corredor, às 2h13,
            // e o vigia só sai da guarita para a ronda das 6h
            for (int hora : List.of(23, 0, 1, 2, 3, 4, 5, 6)) {
                LocalDate dia = hora == 23 ? noite : noite.plusDays(1);
                boolean naGuarita = doCrime && hora >= 3 && hora <= 5;
                if (doCrime && hora == 2) {
                    rondaDoSusto(dia);
                } else if (!naGuarita) {
                    ronda(vigia, dia.atTime(hora, 0).plusSeconds(sorteio.nextInt(150)), SALAS_DA_RONDA.size());
                }
            }
        }
        // Os movimentos do vigia: o sensor da sala percebe o vigia algumas vezes enquanto ele está lá
        for (Ronda ronda : rondas) {
            LocalDateTime quando = ronda.inicio().plusSeconds(4 + sorteio.nextInt(9));
            while (!quando.isAfter(ronda.fim().minusSeconds(4))) {
                movimentos.add(new Movimento(ronda.sala(), quando));
                quando = quando.plusSeconds(25 + sorteio.nextInt(21));
            }
        }
        fantasma();
        // As outras noites também têm movimentos sem vigia: um morcego na Capela, na madrugada de sexta, e a
        // cortina da Biblioteca, que bate com o vento, na madrugada de sábado
        movimento("Capela", LocalDate.of(2026, 11, 27), "03:41:20");
        movimento("Capela", LocalDate.of(2026, 11, 27), "03:41:52");
        movimento("Capela", LocalDate.of(2026, 11, 27), "03:42:31");
        movimento("Biblioteca", LocalDate.of(2026, 11, 28), "04:12:05");
        movimento("Biblioteca", LocalDate.of(2026, 11, 28), "04:12:44");
    }

    /** Uma ronda que começa em inicio e passa pelas primeiras salas da lista, na ordem. */
    static void ronda(String vigia, LocalDateTime inicio, int salas) {
        LocalDateTime quando = inicio;
        for (int i = 0; i < salas; i++) {
            LocalDateTime fim = quando.plusSeconds(SEGUNDOS_POR_SALA.get(i) + sorteio.nextInt(21));
            rondas.add(new Ronda(vigia, SALAS_DA_RONDA.get(i), quando, fim));
            quando = fim;
        }
    }

    /** A ronda das 2h da noite do crime, escrita à mão: o vigia chega ao Corredor às 2h11 e foge às 2h13. */
    static void rondaDoSusto(LocalDate dia) {
        String[][] trechos = {{"Hall", "02:03:00", "02:04:30"}, {"Salão de Baile", "02:04:30", "02:06:35"},
                {"Sala dos Retratos", "02:06:35", "02:08:05"}, {"Biblioteca", "02:08:05", "02:09:40"},
                {"Capela", "02:09:40", "02:10:40"}, {"Escadaria", "02:10:40", "02:11:40"},
                {"Corredor", "02:11:40", "02:13:15"}};
        for (String[] trecho : trechos) {
            rondas.add(new Ronda(VIGIA, trecho[0], dia.atTime(LocalTime.parse(trecho[1])),
                    dia.atTime(LocalTime.parse(trecho[2]))));
        }
    }

    /** Os movimentos do fantasma na madrugada de domingo, e o vigia correndo para a guarita. */
    static void fantasma() {
        LocalDate domingo = SABADO_DO_CRIME.plusDays(1);
        // Escondido no Ateliê desde o fim da Noite das Lendas, debaixo de um lençol, ele se mexe pela primeira vez
        // à 1h41, pega a cópia e vai para a Sala Azul
        for (String hora : List.of("01:41:12", "01:42:05", "01:43:31")) {
            movimento("Ateliê", domingo, hora);
        }
        movimento("Corredor", domingo, "01:44:09");
        for (String hora : List.of("01:44:41", "01:46:15", "01:49:02", "01:53:40", "01:58:11", "02:02:37",
                "02:06:50", "02:10:14", "02:11:58")) {
            movimento("Sala Azul", domingo, hora);
        }
        // Às 2h12, saindo com o original coberto pelo lençol, dá de cara com o vigia no Corredor: esses dois
        // movimentos caem dentro da ronda, e o vigia foge pela Escadaria até a guarita, ao lado do Hall
        movimento("Corredor", domingo, "02:12:40");
        movimento("Corredor", domingo, "02:13:05");
        movimento("Escadaria", domingo, "02:13:31");
        movimento("Hall", domingo, "02:13:57");
        // O fantasma esconde o original no Ateliê, volta para acertar a moldura e se esconde de novo
        movimento("Ateliê", domingo, "02:13:58");
        movimento("Ateliê", domingo, "02:15:20");
        movimento("Corredor", domingo, "02:19:20");
        for (String hora : List.of("02:19:45", "02:24:10", "02:29:33", "02:34:01")) {
            movimento("Sala Azul", domingo, hora);
        }
        movimento("Corredor", domingo, "02:37:26");
        movimento("Ateliê", domingo, "02:38:10");
        movimento("Ateliê", domingo, "02:39:55");
    }

    static void movimento(String sala, LocalDate dia, String hora) {
        movimentos.add(new Movimento(sala, dia.atTime(LocalTime.parse(hora))));
    }

    // ----------------------------------------------------------------- vendas

    static final List<String> TINTAS = List.of("azul-da-prússia", "azul ultramar", "azul cerúleo", "branco de titânio",
            "branco de zinco", "branco de chumbo", "vermelhão", "carmim", "amarelo-ocre", "amarelo de cádmio",
            "terra de siena", "terra de sombra", "preto de marfim", "verde-terra", "verde viridiana");
    static final List<String> OUTROS_PRODUTOS = List.of("Tela 30 x 40 cm", "Tela 50 x 60 cm", "Tela 60 x 73 cm",
            "Pincel chato nº 8", "Pincel redondo nº 2", "Pincel leque nº 4", "Verniz para quadros (frasco 250 ml)",
            "Aguarrás (frasco 500 ml)", "Óleo de linhaça (frasco 250 ml)", "Paleta de madeira", "Cavalete de mesa",
            "Bloco de papel para aquarela A4", "Caderno de esboços", "Lápis grafite 6B", "Espátula de pintura");

    static String tinta(String cor) {
        return "Tinta a óleo " + cor + " (tubo 37 ml)";
    }

    static void vendas() {
        // As compras da história
        venda("Lúcio Vilela", LocalDate.of(2026, 11, 3), "10:14:00", "Tela 73 x 92 cm", 1);  // o tamanho do original
        venda("Lúcio Vilela", LocalDate.of(2026, 11, 5), "16:40:12", FTALOCIANINA, 2);
        venda("Lúcio Vilela", LocalDate.of(2026, 11, 5), "16:40:12", tinta("terra de siena"), 1);
        venda("Lúcio Vilela", LocalDate.of(2026, 11, 5), "16:40:12", tinta("carmim"), 1);
        venda("Lúcio Vilela", LocalDate.of(2026, 11, 19), "11:02:45", FTALOCIANINA, 1);
        venda("Lúcio Vilela", LocalDate.of(2026, 11, 19), "11:02:45", "Verniz para quadros (frasco 250 ml)", 1);
        venda("Gaspar Moreno", LocalDate.of(2026, 11, 12), "15:21:30", FTALOCIANINA, 1);
        venda("Gaspar Moreno", LocalDate.of(2026, 11, 12), "15:21:30", "Tela 50 x 60 cm", 1);
        venda("Norma Valim", LocalDate.of(2026, 11, 20), "09:48:05", FTALOCIANINA, 1);
        venda("Norma Valim", LocalDate.of(2026, 11, 20), "09:48:05", "Tela 30 x 40 cm", 1);
        venda("Norma Valim", LocalDate.of(2026, 11, 20), "09:48:05", "Pincel redondo nº 2", 1);
        venda("Iolanda Sarmento", LocalDate.of(2026, 11, 9), "14:15:40", tinta("azul-da-prússia"), 2);
        venda("Iolanda Sarmento", LocalDate.of(2026, 11, 9), "14:15:40", "Tela 60 x 73 cm", 1);
        venda("Plínio Werneck", LocalDate.of(2026, 11, 6), "17:33:18", FTALOCIANINA, 1);
        venda("Selma Dorneles", LocalDate.of(2026, 11, 17), "10:50:02", FTALOCIANINA, 2);
        venda("Túlio Gusmão", LocalDate.of(2026, 11, 24), "18:05:44", FTALOCIANINA, 1);
        venda("Afonso Quaresma", LocalDate.of(2026, 11, 10), "13:12:09", tinta("preto de marfim"), 2);
        venda("Berenice Galvão", LocalDate.of(2026, 11, 13), "16:02:51", tinta("azul cerúleo"), 1);
        venda("Ítalo Menezes", LocalDate.of(2026, 11, 16), "12:40:26", tinta("carmim"), 1);
        venda("Clóvis Brandt", LocalDate.of(2026, 11, 21), "10:31:14", tinta("azul ultramar"), 1);
        venda("Marisa Lobato", LocalDate.of(2026, 11, 4), "15:55:37", "Verniz para quadros (frasco 250 ml)", 1);

        // O movimento de fundo: de 5 a 9 clientes por dia, de terça (dia 3) a sábado (dia 28). A loja fecha aos
        // domingos e abre das 9h às 19h. Ninguém de fundo compra azul ftalocianina nem a tela de 73 x 92
        List<String> quemCompra = new ArrayList<>(clientes);
        quemCompra.addAll(visitantes.subList(0, 30));
        for (LocalDate dia = LocalDate.of(2026, 11, 3); !dia.isAfter(SABADO_DO_CRIME); dia = dia.plusDays(1)) {
            if (dia.getDayOfWeek() == DayOfWeek.SUNDAY) {
                continue;
            }
            int clientesDoDia = 5 + sorteio.nextInt(5);
            for (int i = 0; i < clientesDoDia; i++) {
                String cliente = quemCompra.get(sorteio.nextInt(quemCompra.size()));
                LocalDateTime quando = dia.atTime(9, 0).plusSeconds(sorteio.nextInt(10 * 3600));
                int itens = 1 + sorteio.nextInt(3);
                Set<String> produtos = new LinkedHashSet<>();
                while (produtos.size() < itens) {
                    produtos.add(sorteio.nextInt(10) < 6
                            ? tinta(TINTAS.get(sorteio.nextInt(TINTAS.size())))
                            : OUTROS_PRODUTOS.get(sorteio.nextInt(OUTROS_PRODUTOS.size())));
                }
                for (String produto : produtos) {
                    vendas.add(new Venda(cliente, produto, produto.startsWith("Tinta") ? 1 + sorteio.nextInt(3) : 1,
                            quando));
                }
            }
        }
    }

    static void venda(String pessoa, LocalDate dia, String hora, String produto, int quantidade) {
        vendas.add(new Venda(pessoa, produto, quantidade, dia.atTime(LocalTime.parse(hora))));
    }

    // --------------------------------------------------------------- copistas

    static void copistas() {
        copista("Lúcio Vilela", DAMA, "2026-09-01", "2026-11-30");
        copista("Gaspar Moreno", DAMA, "2026-10-05", "2026-12-18");
        copista("Iolanda Sarmento", DAMA, "2026-11-02", "2027-01-29");
        copista("Wilma Teodoro", DAMA, "2025-03-02", "2025-06-27");
        copista("Lúcio Vilela", ROMAS, "2026-03-02", "2026-06-26");
        copista("Afonso Quaresma", BARAO, "2026-08-03", "2026-11-27");
        copista("Berenice Galvão", PORTO, "2026-10-01", "2026-12-11");
        copista("Ítalo Menezes", ROMAS, "2026-11-09", "2027-02-26");
        copista("Clóvis Brandt", PORTO, "2026-09-14", "2026-12-04");
        copista("Marisa Lobato", BAILE, "2026-07-06", "2026-10-30");
    }

    static void copista(String pessoa, String obra, String inicio, String fim) {
        copistas.add(new Copista(pessoa, obra, LocalDate.parse(inicio), LocalDate.parse(fim)));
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
        amostras.sort(Comparator.comparing(Amostra::data).thenComparing(Amostra::obra));
        emprestimos.sort(Comparator.comparing(Emprestimo::retirada).thenComparing(Emprestimo::lanterna));
        movimentos.sort(Comparator.comparing(Movimento::quando).thenComparing(Movimento::sala));
        rondas.sort(Comparator.comparing(Ronda::inicio));
        vendas.sort(Comparator.comparing(Venda::quando).thenComparing(Venda::pessoa));
        copistas.sort(Comparator.comparing(Copista::inicio));
        conferir();

        StringBuilder sql = new StringBuilder("""
                -- Gerado por ferramentas/GeradorDoCasoDoMuseu.java. Não edite à mão:
                -- mude o gerador e rode de novo (veja o README).
                """);
        inserir(sql, "museu.pessoas (id, nome, papel)", pessoas,
                p -> List.of(String.valueOf(idDaPessoa.get(p.nome())), texto(p.nome()), texto(p.papel())));
        inserir(sql, "museu.amostras (obra, data, parte, pigmento)", amostras,
                a -> List.of(texto(a.obra()), texto(a.data().toString()), texto(a.parte()), texto(a.pigmento())));
        inserir(sql, "museu.lanternas (lanterna, pessoa_id, retirada, devolucao)", emprestimos,
                e -> List.of(String.valueOf(e.lanterna()), String.valueOf(idDaPessoa.get(e.pessoa())),
                        texto(DATA_HORA.format(e.retirada())),
                        e.devolucao() == null ? "NULL" : texto(DATA_HORA.format(e.devolucao()))));
        inserir(sql, "museu.sensores (sala, data_hora)", movimentos,
                m -> List.of(texto(m.sala()), texto(DATA_HORA.format(m.quando()))));
        inserir(sql, "museu.rondas (pessoa_id, sala, inicio, fim)", rondas,
                r -> List.of(String.valueOf(idDaPessoa.get(r.vigia())), texto(r.sala()),
                        texto(DATA_HORA.format(r.inicio())), texto(DATA_HORA.format(r.fim()))));
        inserir(sql, "museu.vendas (pessoa_id, produto, quantidade, data_hora)", vendas,
                v -> List.of(String.valueOf(idDaPessoa.get(v.pessoa())), texto(v.produto()),
                        String.valueOf(v.quantidade()), texto(DATA_HORA.format(v.quando()))));
        inserir(sql, "museu.copistas (pessoa_id, obra, inicio, fim)", copistas,
                c -> List.of(String.valueOf(idDaPessoa.get(c.pessoa())), texto(c.obra()), texto(c.inicio().toString()),
                        texto(c.fim().toString())));
        Files.writeString(arquivo, sql);
    }

    /** As regras que a história precisa: se o sorteio quebrar alguma, o gerador para antes de escrever. */
    static void conferir() {
        // Ninguém de fundo cai na hora de um movimento que precisa ficar sem vigia, nem tem movimento repetido
        Set<String> vistos = new HashSet<>();
        for (Movimento movimento : movimentos) {
            if (!vistos.add(movimento.sala() + movimento.quando())) {
                throw new IllegalStateException("Movimento repetido: " + movimento);
            }
            LocalTime hora = movimento.quando().toLocalTime();
            if (hora.isAfter(ALARME_DESLIGADO) && hora.isBefore(ALARME_LIGADO)) {
                throw new IllegalStateException("Movimento com o alarme desligado: " + movimento);
            }
        }
        long semVigia = movimentos.stream().filter(m -> rondas.stream().noneMatch(r -> r.sala().equals(m.sala())
                && !m.quando().isBefore(r.inicio()) && !m.quando().isAfter(r.fim()))).count();
        if (semVigia != 30) {
            throw new IllegalStateException("Eram para ser 30 movimentos sem vigia, e são " + semVigia);
        }
        // As rondas de um vigia nunca se cruzam
        for (int i = 1; i < rondas.size(); i++) {
            if (rondas.get(i).inicio().isBefore(rondas.get(i - 1).fim())) {
                throw new IllegalStateException("Rondas cruzadas: " + rondas.get(i - 1) + " e " + rondas.get(i));
            }
        }
        // Só a história compra azul ftalocianina e a tela do tamanho do original
        Set<String> compraramOAzul = new HashSet<>();
        vendas.stream().filter(v -> v.produto().equals(FTALOCIANINA)).forEach(v -> compraramOAzul.add(v.pessoa()));
        if (!compraramOAzul.equals(Set.of("Lúcio Vilela", "Gaspar Moreno", "Norma Valim", "Plínio Werneck",
                "Selma Dorneles", "Túlio Gusmão"))) {
            throw new IllegalStateException("Compradores do azul ftalocianina: " + compraramOAzul);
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

    static String texto(String valor) {
        return "'" + valor.replace("'", "''") + "'";
    }
}
