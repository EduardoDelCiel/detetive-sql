import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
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
import java.util.TreeSet;
import java.util.function.Function;

/**
 * Gera os dados do caso 5, "Nevasca no Hotel Pico Gelado": a migração V14 do banco
 * do caso, em src/main/resources/db/caso, com as tabelas do schema hotel (criadas na V13).
 *
 * <p>Os registros que contam a história são os de
 * docs/planejamento/08-caso-5-nevasca-no-hotel-pico-gelado.md. O resto são
 * distrações sorteadas com semente fixa: rodar de novo gera exatamente o mesmo
 * arquivo. As regras das distrações ficam aqui e são conferidas pelo teste
 * ResolucaoDoCasoDoHotelTests.
 *
 * <p>Para rodar, na raiz do projeto: {@code java ferramentas/GeradorDoCasoDoHotel.java}
 */
public class GeradorDoCasoDoHotel {

    record Pessoa(String nome, String papel) {
    }

    /** Uma ida lá fora pela Porta da Neve. volta é null para quem não voltou. */
    record Viagem(String pessoa, LocalDateTime saida, LocalDateTime volta) {
    }

    record Passagem(String pessoa, String sentido, LocalDateTime quando) {
    }

    /** Uma leitura de termostato. */
    record Leitura(String sala, LocalDateTime quando, BigDecimal graus) {
    }

    /** Uma medida do medidor de neve, com a altura em décimos de centímetro. */
    record Medida(LocalDateTime quando, int decimos) {
    }

    record Aparelho(String codigo, String pessoa, String tipo) {
    }

    record Conexao(String aparelho, String sala, LocalDateTime quando) {
    }

    /** A noite da nevasca: os dados vão das 18h de sexta, 18/12, às 8h de sábado. */
    static final LocalDate SEXTA = LocalDate.of(2026, 12, 18);
    static final LocalDate SABADO = SEXTA.plusDays(1);
    static final LocalDateTime INICIO = hora("18:00:00");
    static final LocalDateTime FIM = hora("08:00:00");
    static final int MINUTOS = (int) Duration.between(INICIO, FIM).toMinutes();

    /** O Bento saiu pela Porta da Neve às 23h10 e ligou o aquecedor do Observatório às 23h43. */
    static final LocalDateTime SAIDA_DO_BENTO = hora("23:10:00");
    static final LocalDateTime MEIA_HORA_DEPOIS = hora("23:40:00");
    static final int AQUECEDOR_LIGADO = minuto(hora("23:43:00"));
    /** A última medida em que nevou alguma coisa. A neve deu uma pausa à 1h10 e voltou à 1h40. */
    static final LocalDateTime ULTIMA_NEVE = hora("02:50:00");
    static final LocalDateTime PAUSA = hora("01:10:00");
    static final LocalDateTime SETE_HORAS = hora("07:00:00");

    static final String SAGUAO = "Saguão";
    static final String BAR = "Bar da Lareira";
    static final String BIBLIOTECA = "Biblioteca";
    static final String RESTAURANTE = "Restaurante";
    static final String SALAO = "Salão de Festas";
    static final String COZINHA = "Cozinha";
    static final String ALA_NORTE = "Ala Norte";
    static final String ALA_SUL = "Ala Sul";
    static final String ALA_DOS_FUNCIONARIOS = "Ala dos Funcionários";
    static final String OBSERVATORIO = "Observatório";
    static final String CAPELA = "Capela";
    static final String SOLARIO = "Solário";
    static final Map<String, String> SALAS = new LinkedHashMap<>();
    static {
        for (String sala : List.of(SAGUAO, BAR, BIBLIOTECA, RESTAURANTE, SALAO, COZINHA, ALA_NORTE, ALA_SUL,
                ALA_DOS_FUNCIONARIOS)) {
            SALAS.put(sala, "aberta");
        }
        for (String sala : List.of(OBSERVATORIO, CAPELA, SOLARIO)) {
            SALAS.put(sala, "fechada no inverno");
        }
    }

    static final String BENTO = "Bento Valadares";
    static final String MARINA = "Marina Telles";
    static final String OTTO = "Otto Brandão";
    static final String DALVA = "Dalva Pires";
    static final String CAIO = "Caio Valadares";
    static final String LIA = "Lia Moreno";
    static final String RUI = "Rui Sampaio";
    static final String ANSELMO = "Anselmo Rocha";
    static final String GRACA = "Graça Lima";
    static final String TADEU = "Tadeu Moura";
    static final String IVO = "Ivo Paes";
    static final String NAIR = "Nair Couto";
    static final String ZECA = "Zeca Antunes";
    static final String ROSA = "Rosa Amaral";
    static final String HELIO = "Hélio Barreto";
    /** Quem só sai na neve quando a história manda: as idas lá fora deles estão escritas à mão. */
    static final Set<String> SO_DA_HISTORIA = Set.of(BENTO, ANSELMO, CAIO, DALVA, OTTO, ROSA, HELIO, TADEU, GRACA,
            ZECA);
    static final String CELULAR_DO_BENTO = "CEL-7316";
    static final String NOTEBOOK_DO_BENTO = "NOT-2208";
    static final String CELULAR_DO_ANSELMO = "CEL-5094";

    static final Random sorteio = new Random(18_12_2026L);
    static final List<Pessoa> pessoas = new ArrayList<>();
    static final List<Viagem> viagens = new ArrayList<>();
    static final List<Passagem> passagens = new ArrayList<>();
    static final List<Leitura> leituras = new ArrayList<>();
    static final List<Medida> medidas = new ArrayList<>();
    static final List<Aparelho> aparelhos = new ArrayList<>();
    static final List<Conexao> conexoes = new ArrayList<>();
    /** Onde cada pessoa está em cada minuto, das 18h às 8h: a sala, ou null lá fora. */
    static final Map<String, String[]> ondeEsta = new HashMap<>();
    /** A ala onde cada pessoa dorme. */
    static final Map<String, String> ala = new HashMap<>();

    public static void main(String[] args) throws IOException {
        historia();
        hospedesDeFundo();
        rotinas();
        viagensDeFundo();
        aplicarViagens();
        medidorDeNeve();
        termostatos();
        aparelhosEConexoes();
        escrever(Path.of("src/main/resources/db/caso/V14__caso_5_dados_do_hotel.sql"));
        List<Leitura> observatorio = leituras.stream().filter(l -> l.sala().equals(OBSERVATORIO)).toList();
        System.out.printf("Gerados: %d pessoas, %d passagens, %d leituras de temperatura, %d medidas de neve,"
                + " %d aparelhos e %d conexões.%n", pessoas.size(), passagens.size(), leituras.size(), medidas.size(),
                aparelhos.size(), conexoes.size());
        System.out.println("Observatório, a última leitura fria e a primeira quente: "
                + observatorio.get(primeiraQueSubiu(observatorio) - 1) + " e "
                + observatorio.get(primeiraQueSubiu(observatorio)));
    }

    // --------------------------------------------------------------- história

    static void historia() {
        // O dono do hotel, os convidados do lançamento do livro e os funcionários
        pessoa(BENTO, "dono", ALA_SUL);
        for (String convidado : List.of(MARINA, OTTO, DALVA, CAIO, LIA, RUI)) {
            pessoa(convidado, "convidado", ALA_SUL);
        }
        for (String funcionario : List.of(ANSELMO, GRACA, TADEU, IVO, NAIR, ZECA)) {
            pessoa(funcionario, "funcionário", ALA_DOS_FUNCIONARIOS);
        }
        pessoa(ROSA, "hóspede", ALA_NORTE);
        pessoa(HELIO, "hóspede", ALA_NORTE);

        // O Bento sai às 23h10 e não volta
        viagens.add(new Viagem(BENTO, SAIDA_DO_BENTO, null));
        // Perto da hora do Bento
        viagem(ROSA, "22:51:10", "23:12:30");     // fumou na varanda e voltou logo depois de o Bento sair
        viagem(HELIO, "23:06:40", "23:09:15");    // olhou a nevasca e voltou antes de o Bento sair
        viagem(CAIO, "23:14:20", "23:31:05");     // foi atrás do tio, para pedir dinheiro
        viagem(DALVA, "23:19:45", "23:26:30");    // fotos da nevasca para a coluna do jornal
        viagem(OTTO, "23:27:10", "23:52:40");     // foi ver se o teleférico ainda descia, para ir embora
        viagem(TADEU, "23:45:30", "00:08:10");    // conferiu o gerador
        // A madrugada
        viagem(ANSELMO, "00:45:10", "01:04:50");  // sopa e cobertores no Observatório
        viagem(GRACA, "01:18:30", "01:26:10");    // lenha para o forno do pão, na pausa da neve
        viagem(ANSELMO, "03:12:00", "03:41:20");  // as pegadas até o abismo, com a neve já parada
        // A manhã
        viagem(ZECA, "07:05:00", "07:41:30");     // limpou a neve da entrada
        viagem(TADEU, "07:20:15", "07:56:40");    // foi ver o teleférico
    }

    static final List<String> PRIMEIROS = List.of("Adriana", "Alberto", "Bianca", "Breno", "Clara", "Cristiano",
            "Débora", "Diogo", "Eduarda", "Emílio", "Fernanda", "Flávio", "Gisele", "Guilherme", "Heloísa", "Henrique",
            "Ingrid", "Jonas", "Júlia", "Kátia", "Leandro", "Luana", "Márcio", "Mirela", "Norberto", "Patrícia",
            "Paulo", "Rebeca", "Roberto", "Sabrina", "Samuel", "Silvana", "Thiago", "Vânia", "Vítor", "Yara");
    static final List<String> SOBRENOMES = List.of("Aguiar", "Azevedo", "Borges", "Cavalcanti", "Coelho", "Cunha",
            "Diniz", "Falcão", "Figueira", "Galvão", "Guerra", "Leal", "Lopes", "Macedo", "Magalhães", "Monteiro",
            "Nunes", "Pacheco", "Pinheiro", "Quintana", "Ramos", "Reis", "Ribeiro", "Salgado", "Toledo", "Vieira",
            "Werneck");

    static void hospedesDeFundo() {
        int criados = 0;
        while (criados < 30) {
            String nome = PRIMEIROS.get(sorteio.nextInt(PRIMEIROS.size())) + " "
                    + SOBRENOMES.get(sorteio.nextInt(SOBRENOMES.size()));
            if (pessoas.stream().noneMatch(p -> p.nome().equals(nome))) {
                pessoa(nome, "hóspede", ALA_NORTE);
                criados++;
            }
        }
    }

    static void pessoa(String nome, String papel, String alaDoQuarto) {
        pessoas.add(new Pessoa(nome, papel));
        ala.put(nome, alaDoQuarto);
    }

    static void viagem(String pessoa, String saida, String volta) {
        viagens.add(new Viagem(pessoa, hora(saida), hora(volta)));
    }

    // --------------------------------------------------------------- onde cada um passou a noite

    /** A rotina da noite: o jantar, a festa do lançamento, a sala depois e o quarto. As idas lá fora vêm depois. */
    static void rotinas() {
        for (Pessoa pessoa : pessoas) {
            // O Bento e o Anselmo têm as conexões escritas à mão
            if (!pessoa.nome().equals(BENTO) && !pessoa.nome().equals(ANSELMO)) {
                ondeEsta.put(pessoa.nome(), new String[MINUTOS + 1]);
            }
        }
        ficar(GRACA, COZINHA, "18:00:00", "23:30:00");
        ficar(GRACA, ALA_DOS_FUNCIONARIOS, "23:30:00", "01:12:00");
        ficar(GRACA, COZINHA, "01:12:00", "01:35:00");
        ficar(GRACA, ALA_DOS_FUNCIONARIOS, "01:35:00", "05:25:00");
        ficar(GRACA, COZINHA, "05:25:00", "08:00:00");
        ficar(TADEU, SAGUAO, "18:00:00", "21:00:00");
        ficar(TADEU, BAR, "21:00:00", "23:40:00");
        ficar(TADEU, ALA_DOS_FUNCIONARIOS, "23:40:00", "07:10:00");
        ficar(TADEU, SAGUAO, "07:10:00", "08:00:00");
        ficar(IVO, SAGUAO, "18:00:00", "00:05:00");
        ficar(IVO, ALA_DOS_FUNCIONARIOS, "00:05:00", "06:20:00");
        ficar(IVO, SAGUAO, "06:20:00", "08:00:00");
        ficar(NAIR, ALA_NORTE, "18:00:00", "19:00:00");
        ficar(NAIR, ALA_SUL, "19:00:00", "20:30:00");
        ficar(NAIR, RESTAURANTE, "20:30:00", "22:30:00");
        ficar(NAIR, ALA_DOS_FUNCIONARIOS, "22:30:00", "06:30:00");
        ficar(NAIR, RESTAURANTE, "06:30:00", "08:00:00");
        ficar(ZECA, SAGUAO, "18:00:00", "20:00:00");
        ficar(ZECA, BAR, "20:00:00", "23:30:00");
        ficar(ZECA, ALA_DOS_FUNCIONARIOS, "23:30:00", "06:50:00");
        ficar(ZECA, SAGUAO, "06:50:00", "08:00:00");

        // Os convidados: a sessão de fotos na Capela, a festa do lançamento e a noite na Ala Sul
        for (String convidado : List.of(MARINA, OTTO, DALVA, CAIO, LIA, RUI)) {
            boolean fotos = Set.of(MARINA, DALVA, LIA, RUI).contains(convidado);
            String depois = Set.of(OTTO, CAIO, LIA).contains(convidado) ? BAR : BIBLIOTECA;
            LocalDateTime dormir = hora("23:55:00").plusMinutes(sorteio.nextInt(50));
            LocalDateTime acordar = hora("06:40:00").plusMinutes(sorteio.nextInt(50));
            ficar(convidado, fotos ? CAPELA : ALA_SUL, INICIO, hora("19:30:00"));
            ficar(convidado, SALAO, hora("19:30:00"), hora("22:30:00"));
            ficar(convidado, depois, hora("22:30:00"), dormir);
            ficar(convidado, ALA_SUL, dormir, acordar);
            ficar(convidado, RESTAURANTE, acordar, FIM);
        }

        // Os hóspedes: o jantar, o bar ou a biblioteca, e o quarto na Ala Norte
        for (Pessoa pessoa : pessoas) {
            if (!pessoa.papel().equals("hóspede")) {
                continue;
            }
            LocalDateTime jantar = hora("19:00:00").plusMinutes(sorteio.nextInt(46));
            LocalDateTime depoisDoJantar = jantar.plusMinutes(60 + sorteio.nextInt(51));
            LocalDateTime dormir = hora("22:20:00").plusMinutes(sorteio.nextInt(121));
            LocalDateTime acordar = hora("06:30:00").plusMinutes(sorteio.nextInt(81));
            ficar(pessoa.nome(), escolher(ALA_NORTE, SAGUAO, BAR), INICIO, jantar);
            ficar(pessoa.nome(), RESTAURANTE, jantar, depoisDoJantar);
            ficar(pessoa.nome(), escolher(BAR, BIBLIOTECA, SAGUAO, BAR), depoisDoJantar, dormir);
            ficar(pessoa.nome(), ALA_NORTE, dormir, acordar);
            ficar(pessoa.nome(), RESTAURANTE, acordar, FIM);
        }
    }

    static void ficar(String pessoa, String sala, String de, String ate) {
        ficar(pessoa, sala, hora(de), hora(ate));
    }

    static void ficar(String pessoa, String sala, LocalDateTime de, LocalDateTime ate) {
        String[] onde = ondeEsta.get(pessoa);
        int fim = ate.equals(FIM) ? MINUTOS : minuto(ate) - 1;
        for (int m = minuto(de); m <= fim; m++) {
            onde[m] = sala;
        }
    }

    /** As idas lá fora de quem não está na história: fumar na varanda, fotografar a neve, um boneco de neve. */
    static void viagensDeFundo() {
        List<String> podem = pessoas.stream().map(Pessoa::nome).filter(nome -> !SO_DA_HISTORIA.contains(nome))
                .toList();
        int feitas = 0;
        while (feitas < 26) {
            String pessoa = podem.get(sorteio.nextInt(podem.size()));
            LocalDateTime saida = hora("18:05:00").plusSeconds(sorteio.nextInt(270 * 60));
            LocalDateTime volta = saida.plusSeconds(180 + sorteio.nextInt(15 * 60));
            if (!volta.isAfter(hora("22:50:00")) && !colide(pessoa, saida, volta)) {
                viagens.add(new Viagem(pessoa, saida, volta));
                feitas++;
            }
        }
        // Depois das 7h, com o dia claro, dois hóspedes vão ver o estrago da nevasca
        List<String> hospedes = pessoas.stream().filter(p -> p.papel().equals("hóspede")).map(Pessoa::nome)
                .filter(nome -> !SO_DA_HISTORIA.contains(nome)).toList();
        int deManha = 0;
        while (deManha < 2) {
            String pessoa = hospedes.get(sorteio.nextInt(hospedes.size()));
            LocalDateTime saida = hora("07:08:00").plusSeconds(sorteio.nextInt(25 * 60));
            LocalDateTime volta = saida.plusSeconds(8 * 60 + sorteio.nextInt(12 * 60));
            if (volta.isBefore(hora("07:58:00")) && !colide(pessoa, saida, volta)) {
                viagens.add(new Viagem(pessoa, saida, volta));
                deManha++;
            }
        }
    }

    /** Duas idas da mesma pessoa precisam de pelo menos 15 minutos entre elas. */
    static boolean colide(String pessoa, LocalDateTime saida, LocalDateTime volta) {
        return viagens.stream().anyMatch(v -> v.pessoa().equals(pessoa)
                && saida.isBefore(v.volta().plusMinutes(15)) && v.saida().isBefore(volta.plusMinutes(15)));
    }

    /** As passagens pela Porta da Neve. Quem vai lá fora passa pelo Saguão antes e depois. */
    static void aplicarViagens() {
        viagens.sort(Comparator.comparing(Viagem::saida));
        for (Viagem viagem : viagens) {
            passagens.add(new Passagem(viagem.pessoa(), "saída", viagem.saida()));
            if (viagem.volta() != null) {
                passagens.add(new Passagem(viagem.pessoa(), "entrada", viagem.volta()));
            }
            String[] onde = ondeEsta.get(viagem.pessoa());
            if (onde == null) {
                continue;
            }
            int saida = minuto(viagem.saida());
            int volta = minuto(viagem.volta());
            for (int m = Math.max(0, saida - 3); m < saida; m++) {
                onde[m] = SAGUAO;
            }
            for (int m = saida; m <= volta; m++) {
                onde[m] = null;
            }
            for (int m = volta + 1; m <= Math.min(MINUTOS, volta + 4); m++) {
                onde[m] = SAGUAO;
            }
        }
    }

    // --------------------------------------------------------------- a neve e os termostatos

    /**
     * Nevou forte até a 1h, parou da 1h10 à 1h30, nevou fraco de novo até as 2h50 e parou de vez. As alturas
     * ficam em décimos de centímetro, para a conta não ter erro de arredondamento.
     */
    static void medidorDeNeve() {
        int altura = 620;
        medidas.add(new Medida(INICIO, altura));
        for (int m = 10; m <= MINUTOS; m += 10) {
            LocalDateTime quando = INICIO.plusMinutes(m);
            int nevou;
            if (!quando.isAfter(hora("01:00:00"))) {
                nevou = 8 + sorteio.nextInt(9);
            } else if (quando.isBefore(hora("01:40:00"))) {
                nevou = 0;
            } else if (!quando.isAfter(ULTIMA_NEVE)) {
                nevou = 3 + sorteio.nextInt(7);
            } else {
                nevou = 0;
            }
            altura += nevou;
            medidas.add(new Medida(quando, altura));
        }
    }

    /**
     * Cada termostato manda a temperatura quando ela muda meio grau desde a última que mandou, ou a cada 2 horas
     * se nada muda. Cada um começa num minuto e manda sempre no mesmo segundo do minuto.
     */
    static void termostatos() {
        for (String sala : SALAS.keySet()) {
            int primeiro = sorteio.nextInt(10);
            int segundo = 5 + sorteio.nextInt(50);
            double ultima = 0;
            int minutoDaUltima = -1;
            for (int m = primeiro; m < MINUTOS; m++) {
                double agora = temperatura(sala, m);
                if (minutoDaUltima < 0 || Math.abs(agora - ultima) >= 0.5 || m - minutoDaUltima >= 120) {
                    BigDecimal graus = BigDecimal.valueOf(agora).setScale(1, RoundingMode.HALF_UP);
                    leituras.add(new Leitura(sala, INICIO.plusMinutes(m).plusSeconds(segundo), graus));
                    ultima = graus.doubleValue();
                    minutoDaUltima = m;
                }
            }
        }
    }

    /** A temperatura de cada sala, m minutos depois das 18h. */
    static double temperatura(String sala, int m) {
        return switch (sala) {
            case SAGUAO -> 19.6 + 0.6 * Math.sin(2 * Math.PI * m / 300.0);
            // A lareira fica acesa até a 1h
            case BAR -> m < 420 ? 23.6 + 0.3 * Math.sin(m / 40.0)
                    : 19.8 + (23.6 + 0.3 * Math.sin(420 / 40.0) - 19.8) * Math.exp(-(m - 420) / 70.0);
            case BIBLIOTECA -> 21.0 + 0.3 * Math.sin(m / 110.0);
            // O jantar, das 19h às 22h30, e o café da manhã, a partir das 6h
            case RESTAURANTE -> 19.5 + aquecimento(m, 60, 270, 3.0, 20, 45) + aquecimento(m, 720, MINUTOS, 2.0, 25, 1);
            // A festa do lançamento, das 19h30 às 23h
            case SALAO -> 17.5 + aquecimento(m, 90, 300, 6.0, 25, 90);
            // O fogão do jantar, das 19h às 22h, e o forno do pão, a partir das 5h30
            case COZINHA -> 19.0 + aquecimento(m, 60, 240, 6.0, 15, 40) + aquecimento(m, 690, MINUTOS, 5.0, 20, 1);
            case ALA_NORTE -> 21.5 + 0.2 * Math.sin(m / 70.0);
            case ALA_SUL -> 21.2 + 0.2 * Math.sin(m / 85.0);
            case ALA_DOS_FUNCIONARIOS -> 20.3 + 0.2 * Math.sin(m / 60.0);
            // Aquecida até as 19h30 para a sessão de fotos do lançamento; depois, esfria a noite toda
            case CAPELA -> m < 90 ? 17.5 : 3.5 + 14.0 * Math.exp(-(m - 90) / 150.0);
            // Toda de vidro: gela de madrugada e esquenta um pouco quando o sol nasce
            case SOLARIO -> m <= 660 ? 1.8 - 2.3 * m / 660.0 : -0.5 + 4.0 * (1 - Math.exp(-(m - 660) / 120.0));
            // Esfria devagar até o aquecedor ser ligado, às 23h43; depois, o termostato segura uns 20 graus
            case OBSERVATORIO -> m < AQUECEDOR_LIGADO ? 3.4 - 1.3 * m / AQUECEDOR_LIGADO
                    : 20.5 - 18.4 * Math.exp(-(m - AQUECEDOR_LIGADO) / 25.0)
                            + 0.25 * Math.sin((m - AQUECEDOR_LIGADO) / 13.0);
            default -> throw new IllegalArgumentException(sala);
        };
    }

    /** Um aquecimento ligado no minuto de e desligado no minuto ate: sobe delta graus aos poucos e depois cai. */
    static double aquecimento(int m, int de, int ate, double delta, double subida, double descida) {
        if (m < de) {
            return 0;
        }
        double topo = delta * (1 - Math.exp(-(Math.min(m, ate) - de) / subida));
        return m <= ate ? topo : topo * Math.exp(-(m - ate) / descida);
    }

    // --------------------------------------------------------------- o Wi-Fi

    static void aparelhosEConexoes() {
        Set<Integer> usados = new HashSet<>(Set.of(7316, 2208, 5094));
        aparelhos.add(new Aparelho(CELULAR_DO_BENTO, BENTO, "celular"));
        aparelhos.add(new Aparelho(NOTEBOOK_DO_BENTO, BENTO, "notebook"));
        aparelhos.add(new Aparelho(CELULAR_DO_ANSELMO, ANSELMO, "celular"));

        // O celular do Bento: a festa, o bar, a biblioteca, o Saguão antes de sair e, depois, só o Observatório,
        // onde ele passou a noite lendo as notícias sobre a própria morte
        conexoes(CELULAR_DO_BENTO, ALA_SUL, "18:04:10");
        conexoes(CELULAR_DO_BENTO, SAGUAO, "18:41:30");
        conexoes(CELULAR_DO_BENTO, SALAO, "19:27:45", "20:46:20");
        conexoes(CELULAR_DO_BENTO, BAR, "22:33:05");
        conexoes(CELULAR_DO_BENTO, BIBLIOTECA, "22:57:40");
        conexoes(CELULAR_DO_BENTO, SAGUAO, "23:06:30");
        conexoes(CELULAR_DO_BENTO, OBSERVATORIO, "23:41:50", "01:02:15", "02:18:40", "03:55:05", "05:21:30",
                "06:47:55", "07:52:10");
        // O notebook ficou ligado na suíte, na Ala Sul
        conexoes(NOTEBOOK_DO_BENTO, ALA_SUL, "18:04:50", "19:40:15", "21:22:40", "23:05:10", "00:48:30", "02:31:55",
                "04:15:20", "05:58:45", "07:42:10");
        // O celular do Anselmo: a festa, a cozinha e as duas saídas da madrugada
        conexoes(CELULAR_DO_ANSELMO, SAGUAO, "18:02:20");
        conexoes(CELULAR_DO_ANSELMO, SALAO, "19:24:50");
        conexoes(CELULAR_DO_ANSELMO, COZINHA, "20:58:15");
        conexoes(CELULAR_DO_ANSELMO, SALAO, "21:40:30");
        conexoes(CELULAR_DO_ANSELMO, COZINHA, "22:41:10");
        conexoes(CELULAR_DO_ANSELMO, BAR, "23:16:45");
        conexoes(CELULAR_DO_ANSELMO, ALA_DOS_FUNCIONARIOS, "23:55:30");
        conexoes(CELULAR_DO_ANSELMO, COZINHA, "00:37:50");
        conexoes(CELULAR_DO_ANSELMO, SAGUAO, "00:43:40");
        conexoes(CELULAR_DO_ANSELMO, OBSERVATORIO, "00:52:30");
        conexoes(CELULAR_DO_ANSELMO, SAGUAO, "01:05:20");
        conexoes(CELULAR_DO_ANSELMO, ALA_DOS_FUNCIONARIOS, "01:09:45", "02:31:10");
        conexoes(CELULAR_DO_ANSELMO, SAGUAO, "03:08:25", "03:42:05");
        conexoes(CELULAR_DO_ANSELMO, ALA_DOS_FUNCIONARIOS, "03:47:30", "05:10:40");
        conexoes(CELULAR_DO_ANSELMO, COZINHA, "06:14:55");
        conexoes(CELULAR_DO_ANSELMO, RESTAURANTE, "06:41:20");
        conexoes(CELULAR_DO_ANSELMO, SAGUAO, "07:11:05");

        // Os outros: o celular vai junto com a pessoa; o notebook e o tablet ficam no quarto
        for (Pessoa pessoa : pessoas) {
            String nome = pessoa.nome();
            if (nome.equals(BENTO) || nome.equals(ANSELMO)) {
                continue;
            }
            String celular = codigo("CEL", usados);
            aparelhos.add(new Aparelho(celular, nome, "celular"));
            conectarCelular(nome, celular);
            boolean hospede = pessoa.papel().equals("hóspede");
            if (Set.of(MARINA, OTTO, DALVA, IVO).contains(nome) || hospede && sorteio.nextInt(100) < 35) {
                String notebook = codigo("NOT", usados);
                aparelhos.add(new Aparelho(notebook, nome, "notebook"));
                conectarNoQuarto(nome, notebook);
            }
            if (nome.equals(LIA) || hospede && sorteio.nextInt(100) < 10) {
                String tablet = codigo("TAB", usados);
                aparelhos.add(new Aparelho(tablet, nome, "tablet"));
                conectarNoQuarto(nome, tablet);
            }
        }
    }

    static void conexoes(String aparelho, String sala, String... horas) {
        for (String quando : horas) {
            conexoes.add(new Conexao(aparelho, sala, hora(quando)));
        }
    }

    static String codigo(String prefixo, Set<Integer> usados) {
        while (true) {
            int numero = 1000 + sorteio.nextInt(9000);
            if (usados.add(numero)) {
                return prefixo + "-" + numero;
            }
        }
    }

    /** O celular se conecta quando a pessoa chega a uma sala, e de novo de tempos em tempos enquanto ela fica. */
    static void conectarCelular(String pessoa, String celular) {
        String[] onde = ondeEsta.get(pessoa);
        String anterior = null;
        int ultima = 0;
        int intervalo = 0;
        for (int m = 0; m < MINUTOS; m++) {
            String sala = onde[m];
            if (sala != null && (!sala.equals(anterior) || m - ultima >= intervalo)) {
                conexoes.add(new Conexao(celular, sala, INICIO.plusMinutes(m).plusSeconds(sorteio.nextInt(60))));
                ultima = m;
                intervalo = 35 + sorteio.nextInt(76);
            }
            anterior = sala;
        }
    }

    /** O notebook ou o tablet fica ligado no quarto, desde a primeira vez que o dono passa por lá. */
    static void conectarNoQuarto(String pessoa, String aparelho) {
        String[] onde = ondeEsta.get(pessoa);
        String quarto = ala.get(pessoa);
        int m = 0;
        while (m < MINUTOS && !quarto.equals(onde[m])) {
            m++;
        }
        for (; m < MINUTOS; m += 60 + sorteio.nextInt(91)) {
            conexoes.add(new Conexao(aparelho, quarto, INICIO.plusMinutes(m).plusSeconds(sorteio.nextInt(60))));
        }
    }

    // --------------------------------------------------------------- utilidades

    @SafeVarargs
    static <T> T escolher(T... opcoes) {
        return opcoes[sorteio.nextInt(opcoes.length)];
    }

    /** Antes do meio-dia é sábado, 19/12; depois, sexta, 18/12. */
    static LocalDateTime hora(String hora) {
        LocalTime horario = LocalTime.parse(hora);
        return (horario.isBefore(LocalTime.NOON) ? SABADO : SEXTA).atTime(horario);
    }

    /** Os minutos desde as 18h de sexta, contando só os minutos inteiros. */
    static int minuto(LocalDateTime quando) {
        return (int) Duration.between(INICIO, quando).toMinutes();
    }

    /** Na lista de leituras de uma sala, a posição da primeira que subiu em relação à anterior. */
    static int primeiraQueSubiu(List<Leitura> daSala) {
        for (int i = 1; i < daSala.size(); i++) {
            if (daSala.get(i).graus().compareTo(daSala.get(i - 1).graus()) > 0) {
                return i;
            }
        }
        throw new IllegalStateException("A temperatura nunca subiu");
    }

    static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    static void escrever(Path arquivo) throws IOException {
        Collator ordemAlfabetica = Collator.getInstance(Locale.forLanguageTag("pt-BR"));
        pessoas.sort(Comparator.comparing(Pessoa::nome, ordemAlfabetica));
        Map<String, Integer> idDaPessoa = new HashMap<>();
        for (int i = 0; i < pessoas.size(); i++) {
            idDaPessoa.put(pessoas.get(i).nome(), i + 1);
        }
        passagens.sort(Comparator.comparing(Passagem::quando));
        leituras.sort(Comparator.comparing(Leitura::quando).thenComparing(Leitura::sala));
        aparelhos.sort(Comparator.comparing(Aparelho::codigo));
        conexoes.sort(Comparator.comparing(Conexao::quando).thenComparing(Conexao::aparelho));
        conferir();

        StringBuilder sql = new StringBuilder("""
                -- Gerado por ferramentas/GeradorDoCasoDoHotel.java. Não edite à mão:
                -- mude o gerador e rode de novo (veja o README).
                """);
        inserir(sql, "hotel.salas (nome, situacao)", new ArrayList<>(SALAS.entrySet()),
                s -> List.of(texto(s.getKey()), texto(s.getValue())));
        inserir(sql, "hotel.pessoas (id, nome, papel)", pessoas,
                p -> List.of(String.valueOf(idDaPessoa.get(p.nome())), texto(p.nome()), texto(p.papel())));
        inserir(sql, "hotel.passagens (pessoa_id, sentido, data_hora)", passagens,
                p -> List.of(String.valueOf(idDaPessoa.get(p.pessoa())), texto(p.sentido()), dataHora(p.quando())));
        inserir(sql, "hotel.temperaturas (sala, data_hora, graus)", leituras,
                l -> List.of(texto(l.sala()), dataHora(l.quando()), l.graus().toPlainString()));
        inserir(sql, "hotel.neve (data_hora, altura_cm)", medidas,
                m -> List.of(dataHora(m.quando()), m.decimos() / 10 + "." + m.decimos() % 10));
        inserir(sql, "hotel.aparelhos (codigo, pessoa_id, tipo)", aparelhos,
                a -> List.of(texto(a.codigo()), String.valueOf(idDaPessoa.get(a.pessoa())), texto(a.tipo())));
        inserir(sql, "hotel.conexoes (aparelho, sala, data_hora)", conexoes,
                c -> List.of(texto(c.aparelho()), texto(c.sala()), dataHora(c.quando())));
        Files.writeString(arquivo, sql);
    }

    /** As regras que a história precisa: se o sorteio quebrar alguma, o gerador para antes de escrever. */
    static void conferir() {
        // 1. As passagens de cada pessoa alternam saída e entrada, e todo mundo volta, menos o Bento
        Map<String, List<Passagem>> porPessoa = new HashMap<>();
        for (Passagem passagem : passagens) {
            if (passagem.quando().isBefore(INICIO) || passagem.quando().isAfter(FIM)) {
                throw new IllegalStateException("Passagem fora da noite: " + passagem);
            }
            porPessoa.computeIfAbsent(passagem.pessoa(), p -> new ArrayList<>()).add(passagem);
        }
        porPessoa.forEach((pessoa, dela) -> {
            for (int i = 0; i < dela.size(); i++) {
                if (!dela.get(i).sentido().equals(i % 2 == 0 ? "saída" : "entrada")) {
                    throw new IllegalStateException("Passagens fora de ordem: " + dela);
                }
            }
            if (dela.size() % 2 == 1 && !pessoa.equals(BENTO)) {
                throw new IllegalStateException("Quem saiu e não voltou: " + pessoa);
            }
        });
        if (!porPessoa.get(BENTO).equals(List.of(new Passagem(BENTO, "saída", SAIDA_DO_BENTO)))) {
            throw new IllegalStateException("O Bento passou pela Porta da Neve mais de uma vez");
        }
        // 2. Até meia hora depois do Bento, só três pessoas saíram
        exigir("Quem saiu até meia hora depois do Bento", saidas(SAIDA_DO_BENTO, MEIA_HORA_DEPOIS),
                Set.of(CAIO, DALVA, OTTO));
        // 3. A neve: forte até a 1h, a pausa da 1h10 à 1h30, fraca até as 2h50 e parada depois
        for (int i = 1; i < medidas.size(); i++) {
            LocalDateTime quando = medidas.get(i).quando();
            boolean nevou = medidas.get(i).decimos() > medidas.get(i - 1).decimos();
            boolean naPausa = !quando.isBefore(PAUSA) && quando.isBefore(hora("01:40:00"));
            if (nevou == (naPausa || quando.isAfter(ULTIMA_NEVE))) {
                throw new IllegalStateException("A neve fora do combinado em " + quando);
            }
        }
        // 4. Depois que a neve parou de vez, e antes das 7h, só o Anselmo saiu. Na pausa, saiu a Graça
        exigir("Quem saiu com a neve parada", saidas(ULTIMA_NEVE, SETE_HORAS), Set.of(ANSELMO));
        exigir("Quem saiu desde a pausa da neve", saidas(PAUSA, SETE_HORAS), Set.of(GRACA, ANSELMO));
        // 5. Às 7h, a única sala fechada no inverno acima de 15 graus é o Observatório. Na primeira leitura da
        //    noite, só a Capela, aquecida para as fotos
        Map<String, Leitura> asSete = new HashMap<>();
        Map<String, Leitura> primeira = new HashMap<>();
        for (Leitura leitura : leituras) {
            if (!leitura.quando().isAfter(SETE_HORAS)) {
                asSete.put(leitura.sala(), leitura);
            }
            primeira.putIfAbsent(leitura.sala(), leitura);
        }
        exigir("As salas fechadas quentes às 7h", fechadasAcimaDe15(asSete), Set.of(OBSERVATORIO));
        exigir("As salas fechadas quentes na primeira leitura", fechadasAcimaDe15(primeira), Set.of(CAPELA));
        // 6. O Observatório esfria sem subir até o aquecedor, e a primeira leitura que sobe vem logo depois dele
        List<Leitura> observatorio = leituras.stream().filter(l -> l.sala().equals(OBSERVATORIO)).toList();
        Leitura fria = observatorio.get(primeiraQueSubiu(observatorio) - 1);
        Leitura quente = observatorio.get(primeiraQueSubiu(observatorio));
        if (minuto(fria.quando()) >= AQUECEDOR_LIGADO || minuto(quente.quando()) > AQUECEDOR_LIGADO + 5) {
            throw new IllegalStateException("O aquecedor não aparece nas leituras: " + fria + " " + quente);
        }
        // 7. No Observatório, só o celular do Bento e o do Anselmo; entre a leitura fria e a quente, só o do Bento
        Set<String> noObservatorio = new TreeSet<>();
        Set<String> quandoEsquentou = new TreeSet<>();
        for (Conexao conexao : conexoes) {
            if (conexao.sala().equals(OBSERVATORIO)) {
                noObservatorio.add(conexao.aparelho());
                if (conexao.quando().isAfter(fria.quando()) && conexao.quando().isBefore(quente.quando())) {
                    quandoEsquentou.add(conexao.aparelho());
                }
            }
        }
        exigir("Os aparelhos no Observatório", noObservatorio, Set.of(CELULAR_DO_BENTO, CELULAR_DO_ANSELMO));
        exigir("Os aparelhos no Observatório quando o aquecedor foi ligado", quandoEsquentou,
                Set.of(CELULAR_DO_BENTO));
        // 8. Ninguém na Capela depois das 19h30, nem no Solário. Nenhum celular se conecta enquanto o dono está lá
        //    fora, a não ser no Observatório, que fica fora do prédio
        Map<String, String> donoDoCelular = new HashMap<>();
        for (Aparelho aparelho : aparelhos) {
            if (aparelho.tipo().equals("celular") && donoDoCelular.put(aparelho.pessoa(), aparelho.codigo()) != null) {
                throw new IllegalStateException("Dois celulares de " + aparelho.pessoa());
            }
        }
        if (donoDoCelular.size() != pessoas.size()) {
            throw new IllegalStateException("Alguém ficou sem celular");
        }
        Map<String, String> pessoaDoCelular = new HashMap<>();
        donoDoCelular.forEach((pessoa, celular) -> pessoaDoCelular.put(celular, pessoa));
        for (Conexao conexao : conexoes) {
            if (conexao.sala().equals(CAPELA) && !conexao.quando().isBefore(hora("19:30:00"))
                    || conexao.sala().equals(SOLARIO)
                    || conexao.quando().isBefore(INICIO) || conexao.quando().isAfter(FIM)) {
                throw new IllegalStateException("Conexão fora da história: " + conexao);
            }
            String dono = pessoaDoCelular.get(conexao.aparelho());
            if (dono != null && !conexao.sala().equals(OBSERVATORIO) && estavaLaFora(dono, conexao.quando())) {
                throw new IllegalStateException("Celular conectado com o dono lá fora: " + conexao);
            }
        }
    }

    static Set<String> saidas(LocalDateTime depoisDe, LocalDateTime ate) {
        Set<String> quem = new TreeSet<>();
        for (Passagem passagem : passagens) {
            if (passagem.sentido().equals("saída") && passagem.quando().isAfter(depoisDe)
                    && !passagem.quando().isAfter(ate)) {
                quem.add(passagem.pessoa());
            }
        }
        return quem;
    }

    static Set<String> fechadasAcimaDe15(Map<String, Leitura> porSala) {
        Set<String> quentes = new TreeSet<>();
        porSala.forEach((sala, leitura) -> {
            if (SALAS.get(sala).equals("fechada no inverno") && leitura.graus().compareTo(BigDecimal.valueOf(15)) > 0) {
                quentes.add(sala);
            }
        });
        return quentes;
    }

    static boolean estavaLaFora(String pessoa, LocalDateTime quando) {
        return viagens.stream().anyMatch(v -> v.pessoa().equals(pessoa) && !quando.isBefore(v.saida())
                && (v.volta() == null || !quando.isAfter(v.volta())));
    }

    static void exigir(String oQue, Set<String> achou, Set<String> esperado) {
        if (!achou.equals(new TreeSet<>(esperado))) {
            throw new IllegalStateException(oQue + ": " + achou + ", e não " + new TreeSet<>(esperado));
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
        return texto(DATA_HORA.format(valor));
    }

    static String texto(String valor) {
        return "'" + valor.replace("'", "''") + "'";
    }
}
