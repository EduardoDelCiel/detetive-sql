import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;

/**
 * Gera os dados do banco do caso: as migrações V2 a V5 do Flyway, em
 * src/main/resources/db/caso.
 *
 * <p>Os registros que contam a história são os de
 * docs/planejamento/04-dados-do-caso.md. O resto são distrações sorteadas com
 * semente fixa: rodar de novo gera exatamente os mesmos arquivos. As regras do
 * planejamento são respeitadas aqui e conferidas pelo teste ResolucaoDoCasoTests.
 *
 * <p>Para rodar, na raiz do projeto: {@code java ferramentas/GeradorDosDadosDoCaso.java}
 */
public class GeradorDosDadosDoCaso {

    record Pessoa(String nome, String cracha, String funcao, String equipe) {
    }

    record Acesso(String cracha, String local, LocalDateTime quando, String resultado) {
    }

    record Compra(String cracha, String loja, String produto, String valor, LocalDateTime quando) {
    }

    record Depoimento(String cracha, LocalDateTime quando, String texto) {
    }

    static final String SALA = "Sala do Troféu";
    static final String REFEITORIO = "Refeitório";
    static final String LIBERADO = "liberado";
    static final String NEGADO = "negado";
    static final String MOCHILA_LIMAO = "Mochila Bug Zero verde-limão";
    static final LocalDate SEXTA = LocalDate.of(2026, 11, 13);

    static final Random sorteio = new Random(13_11_2026L);
    static final List<Pessoa> pessoas = new ArrayList<>();
    static final List<Acesso> acessos = new ArrayList<>();
    static final List<Compra> compras = new ArrayList<>();
    static final List<Depoimento> depoimentos = new ArrayList<>();

    /** Crachás das 19 pessoas da história: nenhuma ganha visita extra à Sala do Troféu. */
    static final Set<String> daHistoria = new HashSet<>();

    /** Acessos escritos à mão (história e apoio aos depoimentos). */
    static final List<Acesso> acessosFixos = new ArrayList<>();

    /** Quem tem a noite de sexta contada nos depoimentos: depois das 20h30, só registros fixos. */
    static final Set<String> quietosNaSexta = new HashSet<>();

    static final Map<String, String> LABORATORIO = Map.ofEntries(
            Map.entry("Os Nulos", "Laboratório 1"), Map.entry("Deu Merge", "Laboratório 1"),
            Map.entry("Loop Infinito", "Laboratório 1"), Map.entry("Ctrl+Z", "Laboratório 1"),
            Map.entry("Select Club", "Laboratório 2"), Map.entry("Sem WHERE", "Laboratório 2"),
            Map.entry("Rollback", "Laboratório 2"), Map.entry("Café com Bug", "Laboratório 2"),
            Map.entry("Commit Sem Push", "Laboratório 3"), Map.entry("Os Indexados", "Laboratório 3"),
            Map.entry("Chave Estrangeira", "Laboratório 3"), Map.entry("Os Normalizados", "Laboratório 3"));

    static final Map<String, String> PRECO = Map.ofEntries(
            Map.entry(MOCHILA_LIMAO, "149.90"), Map.entry("Mochila Bug Zero preta", "149.90"),
            Map.entry("Mochila Bug Zero roxa", "149.90"), Map.entry("Garrafa Bug Zero verde-limão", "59.90"),
            Map.entry("Camiseta Bug Zero", "79.90"), Map.entry("Caneca Bug Zero", "39.90"),
            Map.entry("Patinho de borracha amarelo", "19.90"), Map.entry("Kit de adesivos Bug Zero", "9.90"),
            Map.entry("Café", "6.00"), Map.entry("Pão de queijo", "7.00"), Map.entry("Coxinha", "8.50"),
            Map.entry("Refrigerante", "7.00"), Map.entry("Suco de maracujá", "12.00"),
            Map.entry("Pastel de queijo", "9.00"), Map.entry("Água", "4.00"));

    public static void main(String[] args) throws IOException {
        pessoasDaHistoria();
        pessoasDeFundo();
        acessosDaHistoria();
        comprasDaHistoria();
        depoimentos();
        distracoes();
        escreverMigracoes(Path.of("src/main/resources/db/caso"));
        System.out.printf("Gerados: %d pessoas, %d acessos, %d compras e %d depoimentos.%n",
                pessoas.size(), acessos.size(), compras.size(), depoimentos.size());
    }

    // ---------------------------------------------------------------- pessoas

    static void pessoasDaHistoria() {
        pessoa("Heitor Vasconcelos", "BZ-0001", "organização", null);
        pessoa("Renata Kobayashi", "BZ-0042", "organização", null);
        pessoa("Fábio Nakamura", "BZ-0120", "mentor", null);
        pessoa("Valdemar Rocha", "BZ-0190", "segurança", null);
        pessoa("Otávio Prates", "BZ-0256", "mentor", null);
        pessoa("Zuleide Santos", "BZ-0315", "limpeza", null);
        pessoa("Cíntia Moraes", "BZ-0777", "imprensa", null);
        pessoa("Rogério Lins", "BZ-0779", "imprensa", null);
        pessoa("Larissa Monteiro", "BZ-1022", "participante", "Select Club");
        pessoa("Diego Fontes", "BZ-1080", "participante", "Os Nulos");
        pessoa("Tânia Ribeiro", "BZ-1095", "participante", "Os Nulos");
        pessoa("Murilo Tavares", "BZ-1137", "participante", "Commit Sem Push");
        pessoa("Júlia Prado", "BZ-1140", "participante", "Commit Sem Push");
        pessoa("Paula Reis", "BZ-1150", "participante", "Deu Merge");
        pessoa("Sofia Almeida", "BZ-1177", "participante", "Sem WHERE");
        pessoa("Kauê Andrade", "BZ-1201", "participante", "Select Club");
        pessoa("Caio Mendes", "BZ-1210", "participante", "Deu Merge");
        pessoa("Bianca Torres", "BZ-1290", "participante", "Os Indexados");
        pessoa("Gustavo Lemos", "BZ-1333", "participante", "Sem WHERE");
        pessoas.forEach(p -> daHistoria.add(p.cracha()));
    }

    static void pessoasDeFundo() {
        equipeDoEvento("mentor", "Beatriz Nogueira", "Rafael Antunes", "Helena Cardoso", "Marcos Teixeira");
        equipeDoEvento("organização", "Patrícia Lacerda", "Vinícius Barros", "Simone Arruda", "Leonardo Pires");
        equipeDoEvento("segurança", "Adilson Ferraz");
        equipeDoEvento("limpeza", "Cleide Martins");
        equipeDoEvento("imprensa", "Natália Freitas", "André Queiroz");

        time("Commit Sem Push", "Thiago Moreira", "Camila Duarte", "Rafaela Couto");
        time("Os Nulos", "Lucas Pacheco", "Mariana Lopes", "Wesley Amaral");
        time("Select Club", "Pedro Sales", "Yasmin Castro", "Gabriela Seixas");
        time("Deu Merge", "Bruno Siqueira", "Letícia Campos", "Rui Fagundes");
        time("Sem WHERE", "Igor Batista", "Aline Rezende", "Tatiane Souza");
        time("Os Indexados", "Rodrigo Farias", "Juliana Peixoto", "Mateus Coelho");
        time("Loop Infinito", "Gabriel Lima", "Isabela Teles", "Vitor Ramos", "Clara Bezerra");
        time("Rollback", "Enzo Carvalho", "Lívia Moura", "Renan Dias", "Bruna Toledo");
        time("Chave Estrangeira", "Samuel Vieira", "Débora Pinheiro", "Henrique Aguiar", "Lara Fonseca");
        time("Os Normalizados", "Daniel Cunha", "Raquel Brito", "Arthur Gomes", "Manuela Rios");
        time("Café com Bug", "Leandro Paiva", "Alice Bastos", "Nicolas Sampaio", "Jéssica Viana");
        time("Ctrl+Z", "Fernando Matos", "Priscila Gouveia", "Davi Araújo", "Elisa Freire", "Ricardo Albuquerque");

        for (String nome : List.of("Larissa Monteiro", "Fábio Nakamura", "Beatriz Nogueira", "Enzo Carvalho",
                "Lívia Moura", "Rafael Antunes", "Helena Cardoso", "André Queiroz", "Kauê Andrade", "Yasmin Castro",
                "Júlia Prado", "Thiago Moreira", "Renata Kobayashi", "Heitor Vasconcelos", "Valdemar Rocha",
                "Zuleide Santos", "Cíntia Moraes", "Rogério Lins", "Diego Fontes", "Natália Freitas",
                "Otávio Prates", "Murilo Tavares")) {
            quietosNaSexta.add(cracha(nome));
        }
    }

    static void equipeDoEvento(String funcao, String... nomes) {
        for (String nome : nomes) {
            pessoa(nome, novoCracha(2, 999), funcao, null);
        }
    }

    static void time(String equipe, String... nomes) {
        for (String nome : nomes) {
            pessoa(nome, novoCracha(1001, 1320), "participante", equipe);
        }
    }

    static String novoCracha(int de, int ate) {
        while (true) {
            String cracha = String.format("BZ-%04d", de + sorteio.nextInt(ate - de + 1));
            if (pessoas.stream().noneMatch(p -> p.cracha().equals(cracha))) {
                return cracha;
            }
        }
    }

    static void pessoa(String nome, String cracha, String funcao, String equipe) {
        if (pessoas.stream().anyMatch(p -> p.nome().equals(nome) || p.cracha().equals(cracha))) {
            throw new IllegalStateException("Nome ou crachá repetido: " + nome);
        }
        pessoas.add(new Pessoa(nome, cracha, funcao, equipe));
    }

    static String cracha(String nome) {
        return pessoas.stream().filter(p -> p.nome().equals(nome)).findFirst().orElseThrow().cracha();
    }

    // -------------------------------------------------- registros da história

    static void acessosDaHistoria() {
        for (String quando : List.of("02 09:10", "02 14:30", "03 10:00", "03 16:00", "04 09:30", "05 11:00",
                "05 15:20", "06 10:45")) {
            fixo("BZ-0042", SALA, quando, LIBERADO);                          // Renata monta a vitrine
        }
        fixo("BZ-0001", SALA, "09 08:30", LIBERADO);                           // Heitor coloca o pato
        fixo("BZ-0042", SALA, "09 08:32", LIBERADO);
        for (String quando : List.of("09 10:15", "10 15:40", "11 09:05", "12 11:20", "12 16:45", "13 14:30")) {
            fixo("BZ-1137", SALA, quando, LIBERADO);                          // Murilo estuda a sala
        }
        fixo("BZ-1137", SALA, "10 22:10", NEGADO);                            // e descobre a regra das 22h
        fixo("BZ-1080", SALA, "09 14:00", LIBERADO);
        fixo("BZ-1080", SALA, "11 16:20", LIBERADO);
        for (String quando : List.of("09 22:30", "10 23:10", "11 22:45", "12 22:05", "12 23:40", "13 22:20:44")) {
            fixo("BZ-1080", SALA, quando, NEGADO);                            // Diego quer gravar à noite
        }
        for (String quando : List.of("09 20:01", "09 22:03", "09 23:58", "10 20:00", "10 22:01", "10 23:59",
                "11 20:02", "11 22:02", "11 23:57", "12 20:00", "12 22:04", "12 23:58",
                "13 20:59", "13 21:58:41", "13 23:01:12")) {
            fixo("BZ-0190", SALA, quando, LIBERADO);                          // rondas do Valdemar
        }
        for (String quando : List.of("09 22:31", "10 22:28", "11 22:33", "12 22:30", "13 22:35:48")) {
            fixo("BZ-0315", SALA, quando, LIBERADO);                          // limpeza da Zuleide
        }
        for (String quando : List.of("12 22:30", "13 22:07:33", "13 22:12:05")) {
            fixo("BZ-0777", SALA, quando, LIBERADO);                          // fotos da Cíntia
        }
        fixo("BZ-0001", SALA, "13 22:15:02", LIBERADO);                        // Heitor confere a luz
        fixo("BZ-0256", SALA, "13 22:46:19", LIBERADO);                        // o furto

        // O crachá do Otávio até sumir, no almoço de quarta
        fixo("BZ-0256", "Portaria", "09 08:50", LIBERADO);
        fixo("BZ-0256", "Laboratório 1", "09 09:00", LIBERADO);
        fixo("BZ-0256", "Portaria", "10 08:55", LIBERADO);
        fixo("BZ-0256", "Portaria", "11 08:45", LIBERADO);
        fixo("BZ-0256", "Laboratório 2", "11 10:30", LIBERADO);
        fixo("BZ-0256", REFEITORIO, "11 12:31:07", LIBERADO);

        // Quem estava no almoço de quarta
        fixo("BZ-1177", REFEITORIO, "11 12:05", LIBERADO);
        fixo("BZ-1095", REFEITORIO, "11 12:15", LIBERADO);
        fixo("BZ-0042", REFEITORIO, "11 12:18", LIBERADO);
        fixo("BZ-1137", REFEITORIO, "11 12:24", LIBERADO);
        fixo("BZ-1201", REFEITORIO, "11 12:28", LIBERADO);
        fixo("BZ-1290", REFEITORIO, "11 12:35", LIBERADO);
        fixo("BZ-1080", REFEITORIO, "11 12:40", LIBERADO);
        fixo("BZ-1210", REFEITORIO, "11 12:50", LIBERADO);

        // Paula e Gustavo: compraram a mochila na sexta, mas não almoçaram no refeitório na quarta
        fixo("BZ-1150", "Auditório", "11 11:00", LIBERADO);
        fixo("BZ-1150", REFEITORIO, "12 12:20", LIBERADO);
        fixo("BZ-1150", REFEITORIO, "13 12:10", LIBERADO);
        fixo("BZ-1333", "Portaria", "12 09:00", LIBERADO);
        fixo("BZ-1333", REFEITORIO, "12 12:45", LIBERADO);

        // A sexta do Murilo
        fixo("BZ-1137", "Portaria", "13 08:40", LIBERADO);
        fixo("BZ-1137", "Laboratório 3", "13 08:45", LIBERADO);
        fixo("BZ-1137", REFEITORIO, "13 12:05", LIBERADO);
        fixo("BZ-1137", "Laboratório 3", "13 12:50", LIBERADO);
        fixo("BZ-1137", "Laboratório 3", "13 14:41", LIBERADO);
        fixo("BZ-1137", "Laboratório 3", "13 18:05", LIBERADO);
        fixo("BZ-1137", "Laboratório 3", "13 22:52:30", LIBERADO);              // a volta depois do furto
        fixo("BZ-1137", "Auditório", "14 11:50", LIBERADO);

        // A noite de sexta dos outros, como contam os depoimentos
        fixo("BZ-0779", "Sala de Imprensa", "13 22:25:10", LIBERADO);
        fixo("BZ-0777", "Sala de Imprensa", "13 22:18", LIBERADO);
        fixo(cracha("André Queiroz"), "Sala de Imprensa", "13 21:00", LIBERADO);
        fixo("BZ-0042", "Auditório", "13 21:40", LIBERADO);
        fixo(cracha("Helena Cardoso"), "Auditório", "13 21:35", LIBERADO);
        fixo("BZ-0001", "Auditório", "13 22:22", LIBERADO);
        fixo("BZ-1022", "Lounge", "13 21:05", LIBERADO);
        fixo("BZ-0120", "Lounge", "13 21:10", LIBERADO);
        fixo("BZ-1080", "Lounge", "13 21:15", LIBERADO);
        fixo(cracha("Lívia Moura"), "Lounge", "13 21:20", LIBERADO);
        fixo(cracha("Beatriz Nogueira"), "Lounge", "13 21:30", LIBERADO);
        fixo(cracha("Enzo Carvalho"), "Lounge", "13 21:40", LIBERADO);
        fixo("BZ-1080", "Laboratório 1", "13 22:31", LIBERADO);
        fixo(cracha("Júlia Prado"), "Laboratório 3", "13 19:58", LIBERADO);
        fixo(cracha("Thiago Moreira"), "Laboratório 3", "13 20:15", LIBERADO);
        fixo(cracha("Rafael Antunes"), "Laboratório 3", "13 22:29", LIBERADO);
        fixo("BZ-1201", "Laboratório 2", "13 20:30", LIBERADO);
        fixo(cracha("Yasmin Castro"), "Laboratório 2", "13 20:40", LIBERADO);
        fixo("BZ-1201", "Laboratório 2", "13 22:56", LIBERADO);                 // Kauê volta dos lanches
        fixo(cracha("Cleide Martins"), SALA, "12 07:20", LIBERADO);             // o copo de café na vitrine
        fixo(cracha("Isabela Teles"), "Laboratório 1", "12 15:10", LIBERADO);   // o carregador esquecido
    }

    static void comprasDaHistoria() {
        fixa("BZ-1137", "Loja Oficial", MOCHILA_LIMAO, "113.13", "13 17:12:40");
        fixa("BZ-1137", "Loja Oficial", "Patinho de borracha amarelo", "19.90", "13 17:12:40");
        fixa("BZ-0042", "Loja Oficial", MOCHILA_LIMAO, "113.13", "13 12:50");
        fixa("BZ-1080", "Loja Oficial", MOCHILA_LIMAO, "113.13", "13 19:40");
        fixa("BZ-1080", "Loja Oficial", "Patinho de borracha amarelo", "19.90", "11 10:00");
        fixa("BZ-1150", "Loja Oficial", MOCHILA_LIMAO, "113.13", "13 10:05");
        fixa("BZ-1333", "Loja Oficial", MOCHILA_LIMAO, "113.13", "13 15:30");
        fixa("BZ-1290", "Loja Oficial", MOCHILA_LIMAO, "113.13", "13 23:15");
        fixa("BZ-1095", "Loja Oficial", MOCHILA_LIMAO, "149.90", "11 09:30");
        fixa("BZ-1210", "Loja Oficial", "Mochila Bug Zero preta", "149.90", "13 11:00");
        fixa("BZ-1177", "Loja Oficial", "Garrafa Bug Zero verde-limão", "59.90", "13 16:00");
        fixa("BZ-0256", "Bar do Lounge", "Suco de maracujá", "12.00", "13 22:41");
        fixa("BZ-0256", "Bar do Lounge", "Pastel de queijo", "9.00", "13 22:58");
        // Detalhes para quem investigar além das fases
        fixa("BZ-1137", "Loja Oficial", "Kit de adesivos Bug Zero", "9.90", "12 10:12");
        fixa("BZ-1080", "Loja Oficial", "Camiseta Bug Zero", "79.90", "09 10:40");
        fixa("BZ-1080", "Loja Oficial", "Garrafa Bug Zero verde-limão", "59.90", "10 11:05");
        fixa(cracha("Leandro Paiva"), "Loja Oficial", "Patinho de borracha amarelo", "19.90", "12 11:20");
    }

    static void depoimentos() {
        fixo("BZ-1177", "Auditório", "12 14:02", LIBERADO);   // onde a Sofia esqueceu a mochila azul

        // Os da história, iguais aos de 04-dados-do-caso.md
        depoimento("Valdemar Rocha", "13 23:10", "Na ronda das 22h, passei lá às 21h58 e o pato estava no pedestal. Tirei até foto para o grupo da segurança. Na ronda das 23h, às 23h01, só tinha um patinho de borracha amarelo no lugar e um bilhete escrito \"Quack.\"");
        depoimento("Heitor Vasconcelos", "13 23:15", "Passei na sala às 22h15 para conferir a iluminação da vitrine para as fotos da cerimônia. Estava tudo perfeito. Vocês sabem quanto vale o seguro desse pato? Oitenta mil reais!");
        depoimento("Cíntia Moraes", "13 23:20", "Entrei às 22h07 para fotografar o pato para o telão da cerimônia e voltei às 22h12 porque esqueci a tampa da lente. Ele estava lá nas duas vezes.");
        depoimento("Zuleide Santos", "13 23:25", "Entrei às 22h35 para limpar a redoma, como faço toda noite. O pato estava lá, brilhando. Eu até dei boa noite pra ele.");
        depoimento("Otávio Prates", "13 23:40", "Eu? Passei a noite no karaokê do Lounge, desde as 21h. Cantei Evidências às 22h45, pode perguntar pra qualquer um.");
        depoimento("Rogério Lins", "13 23:50", "Às 23h05 fui fotografar o pedestal vazio e reparei que a câmera do corredor estava com um adesivo do Bug Zero colado na lente.");
        depoimento("Kauê Andrade", "14 00:15", "Às 22h50 fui à máquina de lanches do 2º andar e cruzei com alguém de capuz descendo a escada com uma mochila verde-limão da Loja Oficial. A etiqueta amarela da promoção de Sexta-feira 13 ainda estava pendurada, e a mochila parecia bem pesada. Não vi o rosto.");
        depoimento("Murilo Tavares", "14 00:30", "Passei a noite inteira no Laboratório 3 tentando fazer o deploy funcionar. Não saí de lá nem pra ir ao banheiro.");
        depoimento("Larissa Monteiro", "14 00:40", "Às 22h45 o Otávio estava cantando Evidências no karaokê. Desafinado, mas estava.");
        depoimento("Diego Fontes", "14 00:50", "Eu só queria gravar um reels com o pato à meia-noite da sexta-feira 13! Tentei a semana toda depois das 22h e a porta nunca abria. Comprei até a mochila verde-limão pra combinar com o meu canal.");
        depoimento("Fábio Nakamura", "14 01:00", "O Otávio não largou o microfone das 22h30 às 23h. Ninguém sai do karaokê no meio de Evidências.");
        depoimento("Júlia Prado", "14 01:20", "Lá pelas 22h40 alguém do nosso time saiu para buscar café. Não lembro quem, eu estava concentrada no código.");
        depoimento("Otávio Prates", "14 08:10", "Lembrei de uma coisa: meu crachá sumiu na quarta, no almoço do refeitório, entre meio-dia e uma hora. Como o pessoal da portaria me conhece, fui entrando sem ele e esqueci de avisar.");
        depoimento("Renata Kobayashi", "14 08:30", "Montei aquela vitrine na semana passada, com estas mãos. Na sexta à noite eu estava no Auditório ensaiando a cerimônia com a equipe técnica até as 23h30.");
        depoimento("Sofia Almeida", "14 09:00", "Esqueci minha mochila azul no Auditório na quinta. Alguém viu?");

        // Distrações: nenhuma contradiz a linha do tempo
        depoimento("Patrícia Lacerda", "13 23:55", "O Heitor me pediu para conferir o seguro do troféu na terça. A apólice está em dia e cobre furto.");
        depoimento("André Queiroz", "13 23:58", "Fiquei editando vídeo na Sala de Imprensa até a meia-noite. Não ouvi nada de estranho no corredor.");
        depoimento("Vinícius Barros", "14 00:05", "O Wi-Fi do 2º andar caiu umas três vezes na sexta. Teve equipe que não conseguiu fazer deploy.");
        depoimento("Yasmin Castro", "14 00:10", "O Kauê voltou da máquina de lanches com uma cara estranha, dizendo que tinha visto um fantasma de capuz na escada.");
        depoimento("Rodrigo Farias", "14 00:20", "A Bianca disse que ia comprar a mochila verde-limão porque todo mundo estava comprando. Achei exagero.");
        depoimento("Lucas Pacheco", "14 00:25", "O Diego passou a semana rondando a sala do troféu com um ring light. Achei que ele ia acabar dormindo lá dentro.");
        depoimento("Isabela Teles", "14 00:35", "Alguém viu um carregador de notebook preto? Deixei no Laboratório 1 na quinta.");
        depoimento("Thiago Moreira", "14 00:45", "Nosso projeto está atrasado e o clima na equipe está péssimo. Passei a noite inteira tentando consertar o banco de dados.");
        depoimento("Enzo Carvalho", "14 00:55", "Passei a noite no Lounge. O karaokê estava lotado, e o Otávio não largava o microfone.");
        depoimento("Rafael Antunes", "14 01:05", "Às 22h30 passei pelo Laboratório 3, e o pessoal da Commit Sem Push estava discutindo alto por causa de um bug.");
        depoimento("Beatriz Nogueira", "14 01:10", "Às 22h45 eu estava no karaokê ouvindo o Otávio cantar Evidências. Ele errou a letra duas vezes.");
        depoimento("Helena Cardoso", "14 01:30", "Fiquei no Auditório ajudando a ensaiar a cerimônia até as 23h. A Renata ficou lá o tempo todo.");
        depoimento("Lívia Moura", "14 01:40", "Eu gravei o karaokê no celular. Dá para ver o Otávio cantando às 22h45.");
        depoimento("Marcos Teixeira", "14 02:00", "O servidor de deploy ficou fora do ar entre 22h e 22h30. Várias equipes ficaram paradas esperando.");
        depoimento("Henrique Aguiar", "14 02:10", "Às 23h passei pela escada do 2º andar e estava tudo vazio.");
        depoimento("Adilson Ferraz", "14 07:30", "Passo o turno para o Valdemar às 19h45. Até ali, o pato estava no lugar e ninguém tinha tentado nada estranho.");
        depoimento("Cleide Martins", "14 08:00", "Na quinta de manhã achei um copo de café esquecido em cima da vitrine. Joguei fora e limpei a redoma.");
        depoimento("Natália Freitas", "14 08:20", "Fiz uma matéria sobre o troféu na segunda. Na entrevista, o Heitor disse que o pato vale mais do que o prêmio em dinheiro.");
        depoimento("Leandro Paiva", "14 08:45", "Comprei um patinho amarelo na Loja Oficial para dar de presente. Espero que ninguém ache que fui eu!");
        depoimento("Fernando Matos", "14 09:10", "Ninguém fala de outra coisa no evento. Já tem até bolão para adivinhar quem levou o pato.");
        depoimento("Mariana Lopes", "14 09:20", "O Diego jura que só queria gravar vídeo, mas ele estava obcecado por aquele pato.");
        depoimento("Simone Arruda", "14 09:25", "As câmeras do 1º andar funcionaram a noite toda. Só a do corredor do 2º andar ficou coberta.");
    }

    // ------------------------------------------------------------- distrações

    static void distracoes() {
        for (Pessoa p : pessoas) {
            if (p.cracha().equals("BZ-0190")) {            // o Valdemar só chega para o turno da noite
                for (int dia = 9; dia <= 13; dia++) {
                    talvez(p, "Portaria", sorteado(dia, "19:30", "19:44"));
                }
                continue;
            }
            if (p.cracha().equals("BZ-0315")) {
                noitesDaZuleide(p);
                continue;
            }
            for (int dia : diasDeTrabalho(p)) {
                if (p.funcao().equals("participante")) {
                    diaDeParticipante(p, dia);
                } else {
                    diaDaEquipe(p, dia);
                }
                if (dia >= 9) {
                    comprasDoDia(p, dia);
                }
            }
            if (p.funcao().equals("participante") || chance(0.3)) {
                lembrancinhas(p);
            }
        }
    }

    static List<Integer> diasDeTrabalho(Pessoa p) {
        boolean montagem = p.funcao().equals("organização")
                || p.nome().equals("Adilson Ferraz") || p.nome().equals("Cleide Martins");
        List<Integer> dias = new ArrayList<>(montagem ? List.of(2, 3, 4, 5, 6) : List.of());
        dias.addAll(List.of(9, 10, 11, 12, 13, 14));
        return dias;
    }

    static void diaDeParticipante(Pessoa p, int dia) {
        String lab = LABORATORIO.get(p.equipe());
        if (dia == 14) {                                    // sábado: a cerimônia atrasou duas horas
            if (chance(0.7)) {
                talvez(p, "Portaria", sorteado(14, "08:30", "10:40"));
            }
            if (chance(0.95)) {
                talvez(p, "Auditório", sorteado(14, "11:35", "12:05"));
            }
            return;
        }
        LocalDateTime chegada = dia == 9 ? sorteado(9, "07:30", "08:40") : sorteado(dia, "07:40", "09:30");
        talvez(p, "Portaria", chegada);
        if (dia == 9) {
            talvez(p, "Auditório", sorteado(9, "08:45", "09:05"));            // abertura do evento
        }
        talvez(p, lab, dia == 9 ? sorteado(9, "10:10", "10:40") : chegada.plusMinutes(5 + sorteio.nextInt(15)));
        if (chance(0.85)) {
            LocalDateTime almoco = sorteado(dia, "11:40", "13:20");
            talvez(p, REFEITORIO, almoco);
            if (chance(0.7)) {
                talvez(p, lab, almoco.plusMinutes(25 + sorteio.nextInt(35)));
            }
        }
        if (dia >= 10 && dia <= 12 && chance(0.3)) {
            LocalDateTime palestra = sorteado(dia, "13:55", "14:10");
            talvez(p, "Auditório", palestra);
            if (chance(0.8)) {
                talvez(p, lab, palestra.plusMinutes(70 + sorteio.nextInt(30)));
            }
        }
        if (chance(0.07)) {
            talvez(p, SALA, sorteado(dia, "09:00", "19:30"));                  // foto com o pato
        }
        if (chance(0.55)) {
            LocalDateTime janta = sorteado(dia, "18:20", "20:10");
            talvez(p, REFEITORIO, janta);
            if (chance(0.6)) {
                talvez(p, lab, janta.plusMinutes(30 + sorteio.nextInt(30)));
            }
        }
        if (chance(dia == 13 ? 0.45 : 0.25)) {
            talvez(p, "Lounge", sorteado(dia, "19:30", "23:30"));
        }
        if (chance(0.35)) {
            talvez(p, lab, sorteado(dia, "21:30", "25:30"));                   // virada de noite
        }
        if (dia <= 12 && chance(0.03)) {
            talvez(p, SALA, sorteado(dia, "22:05", "23:55"));                  // curioso barrado na porta
        }
    }

    static void diaDaEquipe(Pessoa p, int dia) {
        if (dia == 14) {
            if (!p.funcao().equals("limpeza") && !p.funcao().equals("segurança")) {
                talvez(p, "Portaria", sorteado(14, "08:00", "09:30"));
                talvez(p, "Auditório", sorteado(14, "09:35", "11:30"));
            }
            return;
        }
        boolean montagem = dia <= 6;
        switch (p.funcao()) {
            case "organização" -> {
                talvez(p, "Portaria", sorteado(dia, "07:30", "08:40"));
                talvez(p, "Auditório", sorteado(dia, "08:45", "10:30"));
                if (chance(0.7)) {
                    talvez(p, REFEITORIO, sorteado(dia, "11:50", "13:30"));
                }
                if (chance(0.5)) {
                    talvez(p, "Auditório", sorteado(dia, "14:00", "17:30"));
                }
                if (montagem && chance(0.6)) {
                    talvez(p, "Laboratório " + (1 + sorteio.nextInt(3)), sorteado(dia, "09:00", "17:00"));
                }
                if (!montagem && chance(0.25)) {
                    talvez(p, "Sala de Imprensa", sorteado(dia, "10:00", "18:00"));
                }
                if (!montagem && chance(0.15)) {
                    talvez(p, SALA, sorteado(dia, "10:00", "18:00"));
                }
            }
            case "mentor" -> {
                talvez(p, "Portaria", sorteado(dia, "08:20", "09:40"));
                int visitas = 2 + sorteio.nextInt(2);
                for (int i = 0; i < visitas; i++) {
                    talvez(p, "Laboratório " + (1 + sorteio.nextInt(3)), sorteado(dia, "09:45", "18:00"));
                }
                if (chance(0.8)) {
                    talvez(p, REFEITORIO, sorteado(dia, "11:50", "13:20"));
                }
                if (chance(0.3)) {
                    talvez(p, "Lounge", sorteado(dia, "19:00", "22:30"));
                }
            }
            case "imprensa" -> {
                talvez(p, "Portaria", sorteado(dia, "08:30", "09:30"));
                talvez(p, "Sala de Imprensa", sorteado(dia, "09:35", "10:30"));
                if (chance(0.6)) {
                    talvez(p, "Auditório", sorteado(dia, "13:55", "14:20"));
                }
                if (chance(0.7)) {
                    talvez(p, "Sala de Imprensa", sorteado(dia, "15:00", "18:30"));
                }
                if (chance(0.6)) {
                    talvez(p, REFEITORIO, sorteado(dia, "12:00", "13:30"));
                }
                if (chance(0.12)) {
                    talvez(p, SALA, sorteado(dia, "10:00", "17:00"));
                }
            }
            case "segurança" -> {                                // o Adilson, de dia
                talvez(p, "Portaria", sorteado(dia, "06:45", "06:58"));
                if (chance(0.8)) {
                    talvez(p, REFEITORIO, sorteado(dia, "12:00", "12:40"));
                }
                if (!montagem) {
                    talvez(p, SALA, sorteado(dia, "13:50", "14:20"));
                }
            }
            case "limpeza" -> {                                  // a Cleide, de dia
                talvez(p, "Portaria", sorteado(dia, "06:20", "06:40"));
                talvez(p, "Auditório", sorteado(dia, "06:50", "07:15"));
                for (int lab = 1; lab <= 3; lab++) {
                    if (chance(0.7)) {
                        talvez(p, "Laboratório " + lab, sorteado(dia, "07:25", "09:30"));
                    }
                }
                if (chance(0.8)) {
                    talvez(p, REFEITORIO, sorteado(dia, "14:00", "15:00"));
                }
            }
            default -> throw new IllegalStateException("Função sem rotina: " + p.funcao());
        }
    }

    static void noitesDaZuleide(Pessoa p) {
        for (int dia = 9; dia <= 13; dia++) {
            talvez(p, "Portaria", sorteado(dia, "18:40", "18:55"));
            talvez(p, REFEITORIO, sorteado(dia, "19:50", "20:20"));
            if (dia < 13) {
                talvez(p, "Auditório", sorteado(dia, "20:55", "21:15"));
                talvez(p, "Laboratório 1", sorteado(dia, "23:00", "23:15"));
                talvez(p, "Laboratório 2", sorteado(dia, "23:16", "23:30"));
                talvez(p, "Laboratório 3", sorteado(dia, "23:31", "23:50"));
            }
        }
        fixo(p.cracha(), "Auditório", "13 21:05", LIBERADO);
        fixo(p.cracha(), "Laboratório 1", "13 23:12", LIBERADO);
        fixo(p.cracha(), "Laboratório 2", "13 23:24", LIBERADO);
        fixo(p.cracha(), "Laboratório 3", "13 23:37", LIBERADO);
    }

    static void comprasDoDia(Pessoa p, int dia) {
        if (chance(0.4)) {
            compra(p, "Lanchonete", "Café", sorteado(dia, "07:30", "10:30"));
        }
        if (dia == 14) {
            return;
        }
        if (chance(0.3)) {
            compra(p, "Lanchonete", um("Pão de queijo", "Coxinha"), sorteado(dia, "15:00", "17:30"));
        }
        if (chance(0.12)) {
            compra(p, "Lanchonete", "Refrigerante", sorteado(dia, "12:00", "21:30"));
        }
        double bar = p.funcao().equals("participante") ? (dia == 13 ? 0.4 : 0.2) : 0.08;
        if (chance(bar)) {
            compra(p, "Bar do Lounge", um("Suco de maracujá", "Pastel de queijo", "Água"), sorteado(dia, "18:30", "24:30"));
        }
    }

    static void lembrancinhas(Pessoa p) {
        String[] produtos = {"Camiseta Bug Zero", "Caneca Bug Zero", "Patinho de borracha amarelo",
                "Kit de adesivos Bug Zero", "Garrafa Bug Zero verde-limão", "Mochila Bug Zero preta",
                "Mochila Bug Zero roxa", MOCHILA_LIMAO};
        double[] chances = {0.35, 0.2, 0.3, 0.35, 0.1, 0.07, 0.05, 0.06};
        for (int i = 0; i < produtos.length; i++) {
            if (produtos[i].startsWith("Mochila") && jaTemMochila(p)) {
                continue;                                    // ninguém compra duas mochilas
            }
            if (chance(chances[i])) {
                // A mochila verde-limão de distração nunca é da sexta (regras 5 e 6)
                int dia = produtos[i].equals(MOCHILA_LIMAO) ? 9 + sorteio.nextInt(4) : 9 + sorteio.nextInt(5);
                compra(p, "Loja Oficial", produtos[i], sorteado(dia, "09:00", "19:50"));
            }
        }
    }

    static boolean jaTemMochila(Pessoa p) {
        return compras.stream().anyMatch(c -> c.cracha().equals(p.cracha()) && c.produto().startsWith("Mochila"));
    }

    // --------------------------------------------------------------- regras

    /** Acesso de distração: só entra se não quebrar nenhuma regra de 04-dados-do-caso.md. */
    static void talvez(Pessoa p, String local, LocalDateTime quando) {
        if (bloqueado(p, local, quando)) {
            return;
        }
        boolean foraDoHorario = quando.getHour() < 8 || quando.getHour() >= 22;
        boolean barrado = local.equals(SALA) && p.funcao().equals("participante") && foraDoHorario;
        acessos.add(new Acesso(p.cracha(), local, quando, barrado ? NEGADO : LIBERADO));
    }

    static void compra(Pessoa p, String loja, String produto, LocalDateTime quando) {
        if (produto.equals(MOCHILA_LIMAO) && quando.toLocalDate().equals(SEXTA)) {
            return;
        }
        if (!bloqueadoNoTempo(p, quando)) {
            compras.add(new Compra(p.cracha(), loja, produto, PRECO.get(produto), quando));
        }
    }

    static boolean bloqueadoNoTempo(Pessoa p, LocalDateTime quando) {
        String c = p.cracha();
        return c.equals("BZ-1333") && quando.isBefore(t("12 09:00"))            // o Gustavo chegou na quinta
                || p.nome().equals("Tatiane Souza") && quando.isAfter(t("11 18:00"))  // a Tatiane saiu na quarta
                || c.equals("BZ-1137") && !quando.isBefore(t("13 00:00"))        // a sexta do Murilo é da história
                || quietosNaSexta.contains(c) && quando.isAfter(t("13 20:30"));
    }

    static boolean bloqueado(Pessoa p, String local, LocalDateTime quando) {
        String c = p.cracha();
        boolean sexta = quando.toLocalDate().equals(SEXTA);
        if (bloqueadoNoTempo(p, quando)) {
            return true;
        }
        // Regras 1 e 4: ninguém da história ganha visita extra, e ninguém entra na sala na sexta à noite
        if (local.equals(SALA) && (daHistoria.contains(c) || sexta && quando.getHour() >= 19
                || quando.getDayOfMonth() >= 14)) {
            return true;
        }
        // Na sexta à noite, a Sala de Imprensa fica só com os registros da história
        if (local.equals("Sala de Imprensa") && sexta && quando.getHour() >= 21) {
            return true;
        }
        // Regra 3: o crachá do Otávio sumiu no almoço de quarta
        if (c.equals("BZ-0256") && quando.isAfter(t("11 12:00"))) {
            return true;
        }
        // Regra 5: a Paula não foi ao refeitório na quarta
        if (c.equals("BZ-1150") && local.equals(REFEITORIO) && quando.getDayOfMonth() == 11) {
            return true;
        }
        // Sem segunda chegada nem segundo almoço perto de um registro escrito à mão
        if (local.equals("Portaria") || local.equals(REFEITORIO)) {
            for (Acesso fixo : acessosFixos) {
                if (fixo.cracha().equals(c) && fixo.local().equals(local)
                        && Math.abs(Duration.between(fixo.quando(), quando).toMinutes()) < 180) {
                    return true;
                }
            }
        }
        return false;
    }

    // -------------------------------------------------------------- ajudantes

    static void fixo(String cracha, String local, String quando, String resultado) {
        Acesso acesso = new Acesso(cracha, local, t(quando), resultado);
        acessos.add(acesso);
        acessosFixos.add(acesso);
    }

    static void fixa(String cracha, String loja, String produto, String valor, String quando) {
        compras.add(new Compra(cracha, loja, produto, valor, t(quando)));
    }

    static void depoimento(String nome, String quando, String texto) {
        depoimentos.add(new Depoimento(cracha(nome), t(quando), texto));
    }

    /** "13 22:46:19" vira 13/11/2026 22:46:19; os segundos são opcionais. */
    static LocalDateTime t(String diaHora) {
        String[] partes = diaHora.split("[ :]");
        int segundos = partes.length > 3 ? Integer.parseInt(partes[3]) : 0;
        return LocalDateTime.of(2026, 11, Integer.parseInt(partes[0]),
                Integer.parseInt(partes[1]), Integer.parseInt(partes[2]), segundos);
    }

    /** Horário sorteado entre "de" e "ate" no dia; "25:30" é 1h30 do dia seguinte. */
    static LocalDateTime sorteado(int dia, String de, String ate) {
        int inicio = minutos(de);
        int minuto = inicio + sorteio.nextInt(minutos(ate) - inicio + 1);
        return LocalDate.of(2026, 11, dia).atStartOfDay().plusMinutes(minuto).plusSeconds(sorteio.nextInt(60));
    }

    static int minutos(String hora) {
        String[] partes = hora.split(":");
        return Integer.parseInt(partes[0]) * 60 + Integer.parseInt(partes[1]);
    }

    static boolean chance(double probabilidade) {
        return sorteio.nextDouble() < probabilidade;
    }

    static String um(String... opcoes) {
        return opcoes[sorteio.nextInt(opcoes.length)];
    }

    // ------------------------------------------------------------ migrações

    static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    static void escreverMigracoes(Path pasta) throws IOException {
        pessoas.sort(Comparator.comparing(Pessoa::cracha));
        Map<String, Integer> id = new HashMap<>();
        for (int i = 0; i < pessoas.size(); i++) {
            id.put(pessoas.get(i).cracha(), i + 1);
        }
        acessos.sort(Comparator.comparing(Acesso::quando).thenComparing(Acesso::cracha));
        compras.sort(Comparator.comparing(Compra::quando).thenComparing(Compra::cracha).thenComparing(Compra::produto));
        depoimentos.sort(Comparator.comparing(Depoimento::quando));

        escrever(pasta.resolve("V2__inserir_pessoas.sql"), "pessoas (id, nome, cracha, funcao, equipe)", pessoas,
                p -> List.of(String.valueOf(id.get(p.cracha())), texto(p.nome()), texto(p.cracha()),
                        texto(p.funcao()), p.equipe() == null ? "NULL" : texto(p.equipe())));
        escrever(pasta.resolve("V3__inserir_acessos.sql"), "acessos (cracha, local, data_hora, resultado)", acessos,
                a -> List.of(texto(a.cracha()), texto(a.local()), texto(DATA_HORA.format(a.quando())),
                        texto(a.resultado())));
        escrever(pasta.resolve("V4__inserir_compras.sql"), "compras (pessoa_id, loja, produto, valor, data_hora)",
                compras, c -> List.of(String.valueOf(id.get(c.cracha())), texto(c.loja()), texto(c.produto()),
                        c.valor(), texto(DATA_HORA.format(c.quando()))));
        escrever(pasta.resolve("V5__inserir_depoimentos.sql"), "depoimentos (pessoa_id, data_hora, texto)",
                depoimentos, d -> List.of(String.valueOf(id.get(d.cracha())), texto(DATA_HORA.format(d.quando())),
                        texto(d.texto())));
    }

    static <T> void escrever(Path arquivo, String tabela, List<T> linhas, Function<T, List<String>> valores)
            throws IOException {
        StringBuilder sql = new StringBuilder("""
                -- Gerado por ferramentas/GeradorDosDadosDoCaso.java. Não edite à mão:
                -- mude o gerador e rode de novo (veja o README).
                """);
        for (int inicio = 0; inicio < linhas.size(); inicio += 500) {
            List<T> bloco = linhas.subList(inicio, Math.min(inicio + 500, linhas.size()));
            sql.append("\nINSERT INTO ").append(tabela).append(" VALUES\n");
            for (int i = 0; i < bloco.size(); i++) {
                sql.append("    (").append(String.join(", ", valores.apply(bloco.get(i))))
                        .append(i < bloco.size() - 1 ? "),\n" : ");\n");
            }
        }
        Files.writeString(arquivo, sql);
    }

    static String texto(String valor) {
        return "'" + valor.replace("'", "''") + "'";
    }
}
