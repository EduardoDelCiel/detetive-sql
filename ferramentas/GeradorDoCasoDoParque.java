import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.text.Collator;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;

/**
 * Gera os dados do caso 2, "Cadê o Pipoca?": a migração V8 do banco do caso,
 * em src/main/resources/db/caso, com as tabelas do schema parque (criadas na V7).
 *
 * <p>Os registros que contam a história são os de
 * docs/planejamento/05-caso-2-cade-o-pipoca.md. O resto são distrações
 * sorteadas com semente fixa: rodar de novo gera exatamente o mesmo arquivo. As
 * regras das distrações ficam aqui e são conferidas pelo teste
 * ResolucaoDoCasoDoParqueTests.
 *
 * <p>Para rodar, na raiz do projeto: {@code java ferramentas/GeradorDoCasoDoParque.java}
 */
public class GeradorDoCasoDoParque {

    record Pessoa(String nome, String papel) {
    }

    record Gato(String nome, String raca, String cor, String dono) {
    }

    record Post(String autor, LocalDateTime quando, String texto, int curtidas) {
    }

    record Turno(String pessoa, String posto, LocalDateTime inicio, LocalDateTime fim) {
    }

    record Passagem(String pessoa, String portao, LocalDateTime quando, String sentido) {
    }

    record Voto(String pessoa, String gato, String aparelho, LocalDateTime quando) {
    }

    static final LocalDate SABADO = LocalDate.of(2026, 11, 21);
    static final LocalDate DOMINGO = LocalDate.of(2026, 11, 22);
    /** Os registros vão até aqui: a investigação acontece antes da final, às 18h de domingo. */
    static final LocalDateTime AGORA = DOMINGO.atTime(17, 30);
    static final String NORTE = "Norte";
    static final String SUL = "Sul";
    static final String ENTRADA = "entrada";
    static final String SAIDA = "saída";
    static final String URSO = "Urso Bolota";
    static final String HASHTAG = " #FeiraDosBichanos";

    static final Random sorteio = new Random(22_11_2026L);
    static final List<Pessoa> pessoas = new ArrayList<>();
    static final List<Gato> gatos = new ArrayList<>();
    static final List<Post> posts = new ArrayList<>();
    static final List<Turno> turnos = new ArrayList<>();
    static final List<Passagem> passagens = new ArrayList<>();
    static final List<Voto> votos = new ArrayList<>();
    static final Set<String> aparelhos = new HashSet<>();

    /** Quem tem as passagens pelas catracas escritas à mão: o sorteio não cria passagens para eles. */
    static final Set<String> catracaFixa = new HashSet<>();
    /** Quem tem os votos escritos à mão: o sorteio não cria votos para eles. */
    static final Set<String> votoFixo = new HashSet<>();
    /** Visitantes sorteados e os dias em que foram ao parque, com a entrada e a saída (ou null: ainda lá). */
    static final Map<String, Map<LocalDate, LocalDateTime[]>> visitas = new HashMap<>();

    public static void main(String[] args) throws IOException {
        pessoasDaHistoria();
        visitantesDeFundo();
        gatos();
        escala();
        catracasDaHistoria();
        catracasDeFundo();
        postsDaHistoria();
        postsDeFundo();
        votosDaHistoria();
        votosDeFundo();
        escrever(Path.of("src/main/resources/db/caso/V8__caso_2_dados_do_parque.sql"));
        System.out.printf("Gerados: %d pessoas, %d gatos, %d posts, %d turnos, %d passagens e %d votos.%n",
                pessoas.size(), gatos.size(), posts.size(), turnos.size(), passagens.size(), votos.size());
    }

    // ---------------------------------------------------------------- pessoas

    static void pessoasDaHistoria() {
        // O crime
        pessoa("Ivone Bastos", "dono de gato");            // dona do Pipoca
        pessoa("Regina Albuquerque", "dono de gato");      // dona da Duquesa: a culpada
        pessoa("Juca Pereira", "funcionário");             // dentro do Urso Bolota às 15h12
        pessoa("Cíntia Moraes", "imprensa");               // a última foto do Pipoca
        // Os outros suspeitos da fase 3
        pessoa("Osvaldo Brito", "dono de gato");
        pessoa("Carla Dutra", "visitante");
        pessoa("Henrique Sá", "visitante");
        // As armadilhas
        pessoa("Bruna Teles", "visitante");                // fã-clube: #PipocaOGato e votos de vários celulares
        pessoa("Rodrigo Saraiva", "visitante");            // pipoca de comer, às 15h15
        pessoa("Sabrina Holanda", "visitante");            // pipoca de comer, às 15h09
        pessoa("Tiago Moura", "funcionário");              // no Urso Bolota às 15h12, mas no sábado
        pessoa("Fernanda Lima", "funcionário");            // no Urso Bolota de manhã
        pessoa("Patrícia Gomes", "visitante");             // entrou às 15h29: entrada não é saída
        pessoa("Hugo Dantas", "visitante");                // entrou às 15h31
        pessoa("Silvana Prates", "visitante");             // saiu às 15h24: antes da hora
        pessoa("Juliano Rocha", "visitante");              // saiu às 15h36: depois da hora
        pessoa("Valéria Jardim", "visitante");             // saiu às 15h27, mas no sábado
        pessoa("Teodoro Bento", "visitante");              // saiu às 15h32, mas no sábado
        // O resto do parque
        pessoa("Lurdes Campos", "funcionário");            // a barraca de pipoca
        pessoa("Rogério Lins", "imprensa");
        pessoa("Wagner Lopes", "organização");
        pessoa("Celso Andrade", "jurado");
        pessoa("Marta Quintana", "jurado");
        pessoa("Heloísa Brandão", "jurado");
        for (String dono : List.of("Dalva Ramos", "Neusa Freitas", "Rui Coelho", "Lívia Martins", "Pedro Arantes",
                "Joaquim Feitosa", "Elaine Couto")) {
            pessoa(dono, "dono de gato");
        }
        for (String funcionario : List.of("Marcelo Duarte", "Sônia Ribeiro", "Edson Matias", "Kelly Andrade",
                "Roberto Nunes", "Aline Furtado", "Fábio Correia", "Gisele Pires", "Hélio Santana", "Joice Martins",
                "Wellington Cruz", "Denise Araújo", "Mauro Bezerra")) {
            pessoa(funcionario, "funcionário");
        }
    }

    static final List<String> PRIMEIROS = List.of("Ana", "Beatriz", "Caio", "Daniela", "Eduarda", "Felipe",
            "Gabriel", "Helena", "Igor", "Joana", "Karina", "Leonardo", "Mariana", "Nicolas", "Olívia", "Paulo",
            "Rafaela", "Samuel", "Tatiana", "Vitor", "Yara", "Alice", "Bernardo", "Clarice", "Davi", "Elisa",
            "Giovana", "Isadora", "Jonas", "Lorena", "Márcio", "Natália", "Otto", "Priscila", "Renato", "Cecília",
            "Vicente", "Laura", "Iara", "Mateus", "Lúcia", "Augusto");
    static final List<String> SOBRENOMES = List.of("Almeida", "Barbosa", "Cardoso", "Esteves", "Farias",
            "Guimarães", "Leal", "Macedo", "Nogueira", "Oliveira", "Paiva", "Queiroga", "Rezende", "Siqueira",
            "Uchoa", "Vasques", "Xavier", "Zanetti", "Carvalho", "Fontana", "Godoy", "Lacerda", "Moreira",
            "Pacheco", "Rangel", "Sampaio", "Teixeira", "Medeiros", "Antunes", "Peixoto");

    static void visitantesDeFundo() {
        int criados = 0;
        while (criados < 58) {
            String nome = PRIMEIROS.get(sorteio.nextInt(PRIMEIROS.size())) + " "
                    + SOBRENOMES.get(sorteio.nextInt(SOBRENOMES.size()));
            if (pessoas.stream().noneMatch(p -> p.nome().equals(nome))) {
                pessoa(nome, "visitante");
                criados++;
            }
        }
    }

    static void pessoa(String nome, String papel) {
        if (pessoas.stream().anyMatch(p -> p.nome().equals(nome))) {
            throw new IllegalStateException("Nome repetido: " + nome);
        }
        pessoas.add(new Pessoa(nome, papel));
    }

    static String papel(String nome) {
        return pessoas.stream().filter(p -> p.nome().equals(nome)).findFirst().orElseThrow().papel();
    }

    // ------------------------------------------------------------------ gatos

    static void gatos() {
        gatos.add(new Gato("Pipoca", "Sem raça definida", "laranja", "Ivone Bastos"));
        gatos.add(new Gato("Duquesa", "Persa", "branca", "Regina Albuquerque"));
        gatos.add(new Gato("Biscoito", "Maine Coon", "caramelo", "Osvaldo Brito"));
        gatos.add(new Gato("Mingau", "Angorá", "branco", "Dalva Ramos"));
        gatos.add(new Gato("Frajola", "Sem raça definida", "preto e branco", "Neusa Freitas"));
        gatos.add(new Gato("Paçoca", "Sem raça definida", "rajado", "Rui Coelho"));
        gatos.add(new Gato("Nina", "Siamês", "creme", "Lívia Martins"));
        gatos.add(new Gato("Tom", "Azul Russo", "cinza", "Pedro Arantes"));
        gatos.add(new Gato("Amora", "Sphynx", "rosado", "Joaquim Feitosa"));
        gatos.add(new Gato("Chico", "Sem raça definida", "preto", "Elaine Couto"));
    }

    // ----------------------------------------------------------------- escala

    static void escala() {
        for (LocalDate dia : List.of(SABADO, DOMINGO)) {
            boolean domingo = dia.equals(DOMINGO);
            // O Urso Bolota: no domingo, às 15h12, quem estava dentro era o Juca; no sábado, o Tiago
            turno("Fernanda Lima", URSO, dia, "10:00", "12:30");
            turno(domingo ? "Juca Pereira" : "Tiago Moura", URSO, dia, "13:00", domingo ? "15:30" : "16:00");
            turno(domingo ? "Tiago Moura" : "Juca Pereira", URSO, dia, domingo ? "16:00" : "16:30", "19:00");
            turno("Lurdes Campos", "Barraca de Pipoca", dia, "10:00", "18:00");
            // No domingo, a Tenda dos Gatos ficou sem ninguém das 15h às 15h30
            turno("Marcelo Duarte", "Tenda dos Gatos", dia, "09:00", "13:00");
            if (domingo) {
                turno("Sônia Ribeiro", "Tenda dos Gatos", dia, "13:00", "15:00");
                turno("Sônia Ribeiro", "Tenda dos Gatos", dia, "15:30", "18:30");
            } else {
                turno("Sônia Ribeiro", "Tenda dos Gatos", dia, "13:00", "18:30");
            }
            turno("Edson Matias", "Bilheteria", dia, "09:00", "14:00");
            turno("Kelly Andrade", "Bilheteria", dia, "14:00", "19:30");
            turno("Roberto Nunes", "Portão Norte", dia, "09:00", "14:00");
            turno("Aline Furtado", "Portão Norte", dia, "14:00", "19:30");
            turno("Fábio Correia", "Portão Sul", dia, "09:00", "14:00");
            turno("Gisele Pires", "Portão Sul", dia, "14:00", "19:30");
            turno("Hélio Santana", "Roda-Gigante", dia, "10:00", "14:00");
            turno("Joice Martins", "Roda-Gigante", dia, "14:00", "19:00");
            turno("Wellington Cruz", "Limpeza", dia, "08:00", "14:00");
            turno("Denise Araújo", "Limpeza", dia, "14:00", "20:00");
            turno("Mauro Bezerra", "Enfermaria", dia, "09:00", "19:00");
        }
    }

    static void turno(String pessoa, String posto, LocalDate dia, String inicio, String fim) {
        turnos.add(new Turno(pessoa, posto, dia.atTime(LocalTime.parse(inicio)), dia.atTime(LocalTime.parse(fim))));
    }

    // --------------------------------------------------------------- catracas

    static void catracasDaHistoria() {
        // Sábado: as saídas entre 15h25 e 15h35 que enganam quem esquece a data
        passagem("Valéria Jardim", NORTE, SABADO, "10:12:40", ENTRADA);
        passagem("Valéria Jardim", SUL, SABADO, "15:27:00", SAIDA);
        passagem("Teodoro Bento", SUL, SABADO, "11:05:18", ENTRADA);
        passagem("Teodoro Bento", NORTE, SABADO, "15:32:00", SAIDA);

        // Domingo: o furto. A pessoa da cesta saiu entre 15h25 e 15h35
        passagem("Regina Albuquerque", NORTE, DOMINGO, "09:45:12", ENTRADA);
        passagem("Regina Albuquerque", NORTE, DOMINGO, "15:27:40", SAIDA);      // com a cesta
        passagem("Regina Albuquerque", SUL, DOMINGO, "15:52:10", ENTRADA);      // de volta, sem a cesta
        passagem("Osvaldo Brito", SUL, DOMINGO, "10:10:05", ENTRADA);
        passagem("Osvaldo Brito", NORTE, DOMINGO, "15:31:05", SAIDA);           // buscar a escova no carro
        passagem("Osvaldo Brito", NORTE, DOMINGO, "16:18:30", ENTRADA);
        passagem("Carla Dutra", NORTE, DOMINGO, "11:30:20", ENTRADA);
        passagem("Carla Dutra", SUL, DOMINGO, "15:26:12", SAIDA);
        passagem("Henrique Sá", SUL, DOMINGO, "13:05:44", ENTRADA);
        passagem("Henrique Sá", SUL, DOMINGO, "15:33:50", SAIDA);
        // As armadilhas em volta do horário
        passagem("Patrícia Gomes", NORTE, DOMINGO, "15:29:10", ENTRADA);
        passagem("Hugo Dantas", SUL, DOMINGO, "15:31:40", ENTRADA);
        passagem("Silvana Prates", SUL, DOMINGO, "12:02:00", ENTRADA);
        passagem("Silvana Prates", SUL, DOMINGO, "15:24:20", SAIDA);
        passagem("Juliano Rocha", NORTE, DOMINGO, "10:48:00", ENTRADA);
        passagem("Juliano Rocha", NORTE, DOMINGO, "15:36:30", SAIDA);

        // Quem esteve nos dois dias
        passagem("Ivone Bastos", NORTE, SABADO, "08:55:30", ENTRADA);
        passagem("Ivone Bastos", NORTE, SABADO, "18:40:00", SAIDA);
        passagem("Ivone Bastos", NORTE, DOMINGO, "08:50:15", ENTRADA);
        passagem("Regina Albuquerque", SUL, SABADO, "09:20:00", ENTRADA);
        passagem("Regina Albuquerque", SUL, SABADO, "18:10:00", SAIDA);
        passagem("Osvaldo Brito", NORTE, SABADO, "09:35:00", ENTRADA);
        passagem("Osvaldo Brito", SUL, SABADO, "18:25:00", SAIDA);
        passagem("Bruna Teles", SUL, SABADO, "10:30:00", ENTRADA);
        passagem("Bruna Teles", SUL, SABADO, "17:45:00", SAIDA);
        passagem("Bruna Teles", NORTE, DOMINGO, "10:05:00", ENTRADA);
        passagem("Cíntia Moraes", NORTE, SABADO, "09:10:00", ENTRADA);
        passagem("Cíntia Moraes", NORTE, SABADO, "18:50:00", SAIDA);
        passagem("Cíntia Moraes", NORTE, DOMINGO, "09:05:00", ENTRADA);
        passagem("Rogério Lins", NORTE, SABADO, "09:12:00", ENTRADA);
        passagem("Rogério Lins", NORTE, SABADO, "13:30:00", SAIDA);
        passagem("Rogério Lins", SUL, DOMINGO, "14:10:00", ENTRADA);
        passagem("Rodrigo Saraiva", SUL, DOMINGO, "13:40:00", ENTRADA);
        passagem("Sabrina Holanda", NORTE, DOMINGO, "12:20:00", ENTRADA);
        passagem("Wagner Lopes", NORTE, SABADO, "07:55:00", ENTRADA);
        passagem("Wagner Lopes", NORTE, SABADO, "19:40:00", SAIDA);
        passagem("Wagner Lopes", NORTE, DOMINGO, "07:58:00", ENTRADA);

        // Os funcionários da história
        passagem("Juca Pereira", NORTE, SABADO, "16:10:00", ENTRADA);
        passagem("Juca Pereira", NORTE, SABADO, "19:15:00", SAIDA);
        passagem("Juca Pereira", NORTE, DOMINGO, "12:40:00", ENTRADA);
        passagem("Juca Pereira", SUL, DOMINGO, "16:05:00", SAIDA);
        passagem("Tiago Moura", NORTE, SABADO, "12:45:00", ENTRADA);
        passagem("Tiago Moura", NORTE, SABADO, "16:20:00", SAIDA);
        passagem("Tiago Moura", NORTE, DOMINGO, "15:48:00", ENTRADA);
        passagem("Fernanda Lima", SUL, SABADO, "09:35:00", ENTRADA);
        passagem("Fernanda Lima", SUL, SABADO, "12:55:00", SAIDA);
        passagem("Fernanda Lima", SUL, DOMINGO, "09:40:00", ENTRADA);
        passagem("Fernanda Lima", SUL, DOMINGO, "12:50:00", SAIDA);
        passagem("Lurdes Campos", SUL, SABADO, "09:30:00", ENTRADA);
        passagem("Lurdes Campos", SUL, SABADO, "18:20:00", SAIDA);
        passagem("Lurdes Campos", SUL, DOMINGO, "09:30:00", ENTRADA);
    }

    static void passagem(String pessoa, String portao, LocalDate dia, String hora, String sentido) {
        catracaFixa.add(pessoa);
        passagens.add(new Passagem(pessoa, portao, dia.atTime(LocalTime.parse(hora)), sentido));
    }

    static String portaoQualquer() {
        return sorteio.nextBoolean() ? NORTE : SUL;
    }

    /** As distrações ficam longe da hora do furto, nos dois dias: só os registros da história ficam ali. */
    static boolean pertoDoFurto(LocalDateTime quando) {
        LocalTime hora = quando.toLocalTime();
        return quando.toLocalDate().equals(DOMINGO)
                ? !hora.isBefore(LocalTime.of(15, 15)) && !hora.isAfter(LocalTime.of(15, 45))
                : !hora.isBefore(LocalTime.of(15, 20)) && !hora.isAfter(LocalTime.of(15, 40));
    }

    static void catracasDeFundo() {
        // Funcionários sem passagens escritas à mão: entram antes do turno e saem depois dele
        for (Turno turno : turnos) {
            if (catracaFixa.contains(turno.pessoa())) {
                continue;
            }
            boolean primeiroDoDia = turnos.stream().filter(t -> t.pessoa().equals(turno.pessoa())
                    && t.inicio().toLocalDate().equals(turno.inicio().toLocalDate()))
                    .min(Comparator.comparing(Turno::inicio)).orElseThrow() == turno;
            boolean ultimoDoDia = turnos.stream().filter(t -> t.pessoa().equals(turno.pessoa())
                    && t.inicio().toLocalDate().equals(turno.inicio().toLocalDate()))
                    .max(Comparator.comparing(Turno::inicio)).orElseThrow() == turno;
            String portao = turno.posto().equals("Portão Norte") ? NORTE
                    : turno.posto().equals("Portão Sul") ? SUL : portaoQualquer();
            if (primeiroDoDia) {
                passagens.add(new Passagem(turno.pessoa(), portao,
                        turno.inicio().minusMinutes(6 + sorteio.nextInt(15)).withSecond(sorteio.nextInt(60)), ENTRADA));
            }
            LocalDateTime saida = turno.fim().plusMinutes(4 + sorteio.nextInt(15)).withSecond(sorteio.nextInt(60));
            if (ultimoDoDia && saida.isBefore(AGORA)) {
                passagens.add(new Passagem(turno.pessoa(), portao, saida, SAIDA));
            }
        }

        // Os jurados e os outros donos de gato ficam o dia inteiro: no domingo, ainda estão lá
        for (Pessoa pessoa : pessoas) {
            boolean ficaODia = pessoa.papel().equals("jurado") || pessoa.papel().equals("dono de gato");
            if (!ficaODia || catracaFixa.contains(pessoa.nome())) {
                continue;
            }
            for (LocalDate dia : List.of(SABADO, DOMINGO)) {
                LocalDateTime entrada = dia.atTime(8, 30).plusMinutes(sorteio.nextInt(80)).withSecond(sorteio.nextInt(60));
                passagens.add(new Passagem(pessoa.nome(), portaoQualquer(), entrada, ENTRADA));
                if (dia.equals(SABADO)) {
                    LocalDateTime saida = dia.atTime(17, 50).plusMinutes(sorteio.nextInt(70)).withSecond(sorteio.nextInt(60));
                    passagens.add(new Passagem(pessoa.nome(), portaoQualquer(), saida, SAIDA));
                }
            }
        }

        // Os visitantes: vão num dia ou nos dois, entram de manhã ou à tarde e ficam de 1h30 a 6h
        for (Pessoa pessoa : pessoas) {
            if (!pessoa.papel().equals("visitante") || catracaFixa.contains(pessoa.nome())) {
                continue;
            }
            int quais = sorteio.nextInt(10);
            List<LocalDate> dias = quais < 4 ? List.of(SABADO) : quais < 8 ? List.of(DOMINGO) : List.of(SABADO, DOMINGO);
            Map<LocalDate, LocalDateTime[]> daPessoa = new HashMap<>();
            for (LocalDate dia : dias) {
                LocalDateTime entrada;
                LocalDateTime saida;
                do {
                    entrada = dia.atTime(9, 0).plusMinutes(sorteio.nextInt(6 * 60)).withSecond(sorteio.nextInt(60));
                    saida = entrada.plusMinutes(90 + sorteio.nextInt(270)).withSecond(sorteio.nextInt(60));
                } while (pertoDoFurto(entrada) || pertoDoFurto(saida) || saida.toLocalTime().isAfter(LocalTime.of(19, 45)));
                passagens.add(new Passagem(pessoa.nome(), portaoQualquer(), entrada, ENTRADA));
                if (saida.isBefore(AGORA) || dia.equals(SABADO)) {
                    passagens.add(new Passagem(pessoa.nome(), portaoQualquer(), saida, SAIDA));
                } else {
                    saida = null;
                }
                daPessoa.put(dia, new LocalDateTime[] {entrada, saida});
            }
            visitas.put(pessoa.nome(), daPessoa);
        }
    }

    // ------------------------------------------------------------------ posts

    static void postsDaHistoria() {
        post("Ivone Bastos", SABADO, "10:15:00", "O #PipocaOGato chegou para a feira! Amanhã é a final 🧡", 812);
        post("Cíntia Moraes", SABADO, "16:40:00",
                "📸 O #pipocaogato venceu a semifinal e nem acordou para comemorar", 1290);
        post("Cíntia Moraes", DOMINGO, "11:20:00", "📸 O #PipocaOGato posando para a capa do jornal de amanhã", 954);
        post("Ivone Bastos", DOMINGO, "14:52:10", "Pronto para a final! #PipocaOGato 🧡", 1033);
        // A janela do sumiço: das 15h às 15h20 de domingo
        post("Bruna Teles", DOMINGO, "15:06:15", "O #PipocaOGato tá dormindo igual um anjo na caixa 😍", 377);
        post("Sabrina Holanda", DOMINGO, "15:09:30", "Fila gigante na barraca de pipoca 😅", 41);
        post("Cíntia Moraes", DOMINGO, "15:12:30",
                "📸 Último cochilo do #pipocaogato antes da final 😴 E olha quem veio dar tchau: o Urso Bolota! 🐻", 2110);
        post("Rodrigo Saraiva", DOMINGO, "15:15:20", "Pipoca doce da barraca da Dona Lurdes, a melhor da cidade 🍿", 58);
        // Depois do sumiço
        post("Ivone Bastos", DOMINGO, "15:22:30",
                "SOCORRO! Levaram o #PipocaOGato da Tenda dos Gatos! Gato laranja, bigode torto. Quem viu??", 4870);
        post("Bruna Teles", DOMINGO, "15:25:50", "#PIPOCAOGATO SUMIU!!! Fã-clube, todo mundo procurando!", 1650);
        post("Cíntia Moraes", DOMINGO, "15:41:00",
                "Ajudem a achar o #pipocaogato! A foto das 15h12 foi a última que eu tirei dele.", 3302);
        post("Wagner Lopes", DOMINGO, "16:10:00",
                "A organização está ajudando a procurar o Pipoca. A final continua marcada para as 18h.", 920);
        post("Regina Albuquerque", DOMINGO, "16:45:00", "Duquesa pronta para brilhar na final 👑", 140);
        // O outro fotógrafo só posta quando está no parque (veja as catracas)
        post("Rogério Lins", SABADO, "11:05:00", "📸 Abertura da Feira dos Bichanos: dez gatos na disputa", 433);
        post("Rogério Lins", DOMINGO, "16:20:00", "📸 Voluntários procurando o Pipoca pelo parque inteiro", 1187);
    }

    static void post(String autor, LocalDate dia, String hora, String texto, int curtidas) {
        posts.add(new Post(autor, dia.atTime(LocalTime.parse(hora)), texto + HASHTAG, curtidas));
    }

    static final List<String> SOBRE_A_FEIRA = List.of(
            "Que dia lindo no Parque Girassol!",
            "Primeira vez na Feira dos Bichanos e já quero voltar 😻",
            "A roda-gigante tem a melhor vista do parque! 🎡",
            "Fila de meia hora na roda-gigante, mas valeu",
            "Tirei foto com o Urso Bolota!!! 🐻",
            "O Urso Bolota dançando perto da roda-gigante é tudo 😂",
            "Comprei um arranhador lindo numa barraca da feira",
            "Algodão-doce numa mão e gatinho no colo",
            "Olha o tamanho do Biscoito! Parece um leão 🦁",
            "A Duquesa tem mais laquê que eu 💅",
            "O Mingau dormiu no colo da jurada kkkkk",
            "Frajola e Paçoca brigando por um ratinho de pano 🐭",
            "Nina, a siamesa mais elegante da feira",
            "O Tom tem os olhos mais verdes que eu já vi",
            "A Amora não tem pelo nenhum, mas tem muita atitude",
            "O Chico roubou a cena na Tenda dos Gatos",
            "Meu filho quer levar todos os gatos para casa",
            "Lanche no gramado do Parque Girassol, perfeito",
            "Quem mais está torcendo pela Nina na final?",
            "Ganhei um chaveiro de patinha na barraca de brindes");
    static final List<String> SOBRE_A_PIPOCA_DE_COMER = List.of(
            "A pipoca doce daqui é a melhor da cidade 🍿",
            "Pipoca salgada e refrigerante: combinação perfeita",
            "Fila na barraca de pipoca, mas vale cada minuto",
            "Derrubei a pipoca inteira no chão 😭",
            "Pipoca colorida para a criançada!");
    static final List<String> FAS_DO_PIPOCA = List.of(
            "Vim de longe só para ver o #PipocaOGato 🧡",
            "O #pipocaogato é o gato mais fofo do Brasil, não aceito discussão",
            "#PIPOCAOGATO PRESIDENTE 🧡🧡🧡",
            "O bigode torto do #PipocaOGato me pegou 😍",
            "Votem no #pipocaogato no app da feira!",
            "Consegui chegar pertinho do #PipocaoGato!");
    static final List<String> DEPOIS_DO_SUMICO = List.of(
            "Alguém viu o #PipocaOGato? Gato laranja, bigode torto! 😰",
            "#PIPOCAOGATO SUMIU?! Que tristeza",
            "Procurando o #pipocaogato perto da roda-gigante, nada ainda",
            "Gente, compartilhem: o #PipocaOGato sumiu da Tenda dos Gatos!",
            "Será que vai ter final sem o #PipocaOGato? 😢",
            "Todo mundo olhando embaixo das barracas atrás do #pipocaogato");
    static final List<String> DA_IMPRENSA = List.of(
            "📸 A Duquesa sendo penteada antes da apresentação",
            "📸 Bastidores da Tenda dos Gatos",
            "📸 O Urso Bolota e a criançada na roda-gigante",
            "📸 Os jurados conferindo cada bigode",
            "📸 O Biscoito pesa 9 kg de puro charme",
            "📸 A fila da roda-gigante dá volta no lago");

    static void postsDeFundo() {
        LocalDateTime sumico = DOMINGO.atTime(15, 20);
        Set<String> jaPostado = new HashSet<>();
        int feitos = 0;
        while (feitos < 330) {
            // Quem posta: um visitante sorteado (no dia e na hora em que estava no parque), alguém da imprensa
            // ou um dono de gato
            LocalDate dia = sorteio.nextInt(5) < 2 ? SABADO : DOMINGO;
            String autor;
            LocalDateTime quando;
            int tipo = sorteio.nextInt(10);
            if (tipo < 7) {
                List<String> naqueleDia = visitas.entrySet().stream()
                        .filter(v -> v.getValue().containsKey(dia)).map(Map.Entry::getKey).sorted().toList();
                autor = naqueleDia.get(sorteio.nextInt(naqueleDia.size()));
                LocalDateTime[] estadia = visitas.get(autor).get(dia);
                LocalDateTime ate = estadia[1] != null ? estadia[1] : AGORA;
                long minutos = java.time.Duration.between(estadia[0], ate).toMinutes();
                quando = estadia[0].plusMinutes(1 + sorteio.nextInt((int) Math.max(1, minutos - 1)))
                        .withSecond(sorteio.nextInt(60));
            } else {
                // Quem fica no parque das 10h40 às 17h30 nos dois dias (veja as catracas)
                List<String> oDiaTodo = List.of("Cíntia Moraes", "Bruna Teles", "Dalva Ramos", "Neusa Freitas",
                        "Lívia Martins", "Pedro Arantes", "Elaine Couto");
                autor = oDiaTodo.get(sorteio.nextInt(oDiaTodo.size()));
                quando = dia.atTime(10, 40).plusMinutes(sorteio.nextInt(6 * 60 + 50)).withSecond(sorteio.nextInt(60));
            }
            if (quando.isAfter(AGORA)) {
                continue;
            }
            boolean imprensa = papel(autor).equals("imprensa");
            boolean depoisDoSumico = !quando.isBefore(sumico);
            // Nada com "pipoca" perto do sumiço: lá, só os posts da história
            boolean pertoDoSumico = dia.equals(DOMINGO) && !quando.toLocalTime().isBefore(LocalTime.of(14, 45))
                    && quando.toLocalTime().isBefore(LocalTime.of(15, 25));
            String texto;
            int sorte = sorteio.nextInt(100);
            if (imprensa) {
                texto = DA_IMPRENSA.get(sorteio.nextInt(DA_IMPRENSA.size()));
            } else if (autor.equals("Bruna Teles") && depoisDoSumico) {
                // A Bruna cuida do fã-clube: depois do sumiço, só fala do Pipoca
                if (pertoDoSumico) {
                    continue;
                }
                texto = DEPOIS_DO_SUMICO.get(sorteio.nextInt(DEPOIS_DO_SUMICO.size()));
            } else if (sorte < 18 && !pertoDoSumico) {
                texto = SOBRE_A_PIPOCA_DE_COMER.get(sorteio.nextInt(SOBRE_A_PIPOCA_DE_COMER.size()));
            } else if (sorte < 40 && !pertoDoSumico) {
                List<String> sobreOGato = depoisDoSumico ? DEPOIS_DO_SUMICO : FAS_DO_PIPOCA;
                texto = sobreOGato.get(sorteio.nextInt(sobreOGato.size()));
            } else {
                texto = SOBRE_A_FEIRA.get(sorteio.nextInt(SOBRE_A_FEIRA.size()));
            }
            // Das 14h30 às 15h45 de domingo, o urso estava com a cesta, longe da roda-gigante: ninguém posta sobre ele
            boolean ursoOcupado = dia.equals(DOMINGO) && !quando.toLocalTime().isBefore(LocalTime.of(14, 30))
                    && quando.toLocalTime().isBefore(LocalTime.of(15, 45));
            if (ursoOcupado && texto.contains("Urso Bolota")) {
                continue;
            }
            // A foto das 15h12 é a última da Cíntia antes de ela sair procurando o Pipoca
            boolean cintiaProcurando = autor.equals("Cíntia Moraes") && dia.equals(DOMINGO)
                    && !quando.toLocalTime().isBefore(LocalTime.of(14, 45))
                    && quando.toLocalTime().isBefore(LocalTime.of(15, 45));
            if (cintiaProcurando) {
                continue;
            }
            // Ninguém repete o mesmo post no mesmo dia
            if (!jaPostado.add(autor + "|" + dia + "|" + texto)) {
                continue;
            }
            posts.add(new Post(autor, quando, texto + HASHTAG, sorteio.nextInt(imprensa ? 900 : 260)));
            feitos++;
        }
    }

    // ------------------------------------------------------------------ votos

    static void votosDaHistoria() {
        // A culpada: na Duquesa, de seis aparelhos diferentes
        List<String> daRegina = List.of("11:02:15", "15:41:10", "15:58:40", "16:07:05", "16:22:30", "16:35:50");
        for (String hora : daRegina) {
            voto("Regina Albuquerque", "Duquesa", novoAparelho(), hora);
        }
        // Os outros suspeitos: um aparelho cada. O Osvaldo vota muito, mas sempre do mesmo celular
        String doOsvaldo = novoAparelho();
        for (String hora : List.of("10:05:30", "10:50:12", "11:40:48", "12:25:03", "13:10:27", "14:00:55",
                "14:45:19", "16:30:41", "17:15:08")) {
            voto("Osvaldo Brito", "Biscoito", doOsvaldo, hora);
        }
        String doHenrique = novoAparelho();
        voto("Henrique Sá", "Pipoca", doHenrique, "13:20:37");
        voto("Henrique Sá", "Pipoca", doHenrique, "14:40:02");
        voto("Carla Dutra", "Mingau", novoAparelho(), "12:10:44");
        // O fã-clube do Pipoca: a Bruna votou dos celulares de todo mundo do fã-clube
        List<String> daBruna = List.of("10:12:00", "10:31:25", "11:05:40", "11:47:13", "12:30:58", "13:15:22",
                "14:02:47", "14:55:31");
        String primeiro = novoAparelho();
        for (int i = 0; i < daBruna.size(); i++) {
            voto("Bruna Teles", "Pipoca", i == 0 || i == 4 ? primeiro : novoAparelho(), daBruna.get(i));
        }
        voto("Ivone Bastos", "Pipoca", novoAparelho(), "10:00:20");
        votoFixo.addAll(List.of("Regina Albuquerque", "Osvaldo Brito", "Henrique Sá", "Carla Dutra", "Bruna Teles",
                "Ivone Bastos"));
    }

    static void voto(String pessoa, String gato, String aparelho, String hora) {
        votos.add(new Voto(pessoa, gato, aparelho, DOMINGO.atTime(LocalTime.parse(hora))));
    }

    static String novoAparelho() {
        while (true) {
            String codigo = String.format("%04X-%04X", sorteio.nextInt(0x10000), sorteio.nextInt(0x10000));
            if (aparelhos.add(codigo)) {
                return codigo;
            }
        }
    }

    static void votosDeFundo() {
        // Quem estava no parque no domingo vota no app: de 1 a 3 votos, de um aparelho só. Algumas pessoas usam
        // dois aparelhos (o celular e o tablet), mas nenhuma delas é suspeita
        List<String> eleitores = new ArrayList<>();
        visitas.entrySet().stream().filter(v -> v.getValue().containsKey(DOMINGO)).map(Map.Entry::getKey)
                .sorted().forEach(eleitores::add);
        pessoas.stream().filter(p -> p.papel().equals("dono de gato") || p.papel().equals("jurado"))
                .map(Pessoa::nome).filter(nome -> !votoFixo.contains(nome)).forEach(eleitores::add);
        int comDoisAparelhos = 0;
        List<String> nomesDosGatos = gatos.stream().map(Gato::nome).toList();
        for (String eleitor : eleitores) {
            if (votoFixo.contains(eleitor) || papel(eleitor).equals("jurado") || sorteio.nextInt(100) >= 70) {
                continue;
            }
            List<String> seus = new ArrayList<>(List.of(novoAparelho()));
            if (comDoisAparelhos < 6 && sorteio.nextInt(4) == 0) {
                seus.add(novoAparelho());
                comDoisAparelhos++;
            }
            String gato = papel(eleitor).equals("dono de gato")
                    ? gatos.stream().filter(g -> g.dono().equals(eleitor)).findFirst().orElseThrow().nome()
                    : sorteio.nextInt(3) == 0 ? "Pipoca" : nomesDosGatos.get(sorteio.nextInt(nomesDosGatos.size()));
            int quantos = seus.size() + sorteio.nextInt(2);
            for (int i = 0; i < quantos; i++) {
                LocalDateTime quando = DOMINGO.atTime(10, 0).plusMinutes(sorteio.nextInt(7 * 60 + 29))
                        .withSecond(sorteio.nextInt(60));
                votos.add(new Voto(eleitor, gato, seus.get(i % seus.size()), quando));
            }
        }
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
        Map<String, Integer> idDoGato = new HashMap<>();
        for (int i = 0; i < gatos.size(); i++) {
            idDoGato.put(gatos.get(i).nome(), i + 1);
        }
        posts.sort(Comparator.comparing(Post::quando).thenComparing(Post::autor));
        turnos.sort(Comparator.comparing(Turno::inicio).thenComparing(Turno::posto));
        passagens.sort(Comparator.comparing(Passagem::quando).thenComparing(Passagem::pessoa));
        votos.sort(Comparator.comparing(Voto::quando).thenComparing(Voto::pessoa));

        StringBuilder sql = new StringBuilder("""
                -- Gerado por ferramentas/GeradorDoCasoDoParque.java. Não edite à mão:
                -- mude o gerador e rode de novo (veja o README).
                """);
        inserir(sql, "parque.pessoas (id, nome, papel)", pessoas,
                p -> List.of(String.valueOf(idDaPessoa.get(p.nome())), texto(p.nome()), texto(p.papel())));
        inserir(sql, "parque.gatos (id, nome, raca, cor, dono_id)", gatos,
                g -> List.of(String.valueOf(idDoGato.get(g.nome())), texto(g.nome()), texto(g.raca()), texto(g.cor()),
                        String.valueOf(idDaPessoa.get(g.dono()))));
        inserir(sql, "parque.posts (autor, data_hora, texto, curtidas)", posts,
                p -> List.of(texto(p.autor()), texto(DATA_HORA.format(p.quando())), texto(p.texto()),
                        String.valueOf(p.curtidas())));
        inserir(sql, "parque.escala (pessoa_id, posto, inicio, fim)", turnos,
                t -> List.of(String.valueOf(idDaPessoa.get(t.pessoa())), texto(t.posto()),
                        texto(DATA_HORA.format(t.inicio())), texto(DATA_HORA.format(t.fim()))));
        for (String portao : List.of(NORTE, SUL)) {
            inserir(sql, "parque.catraca_" + portao.toLowerCase(Locale.ROOT) + " (pessoa_id, data_hora, sentido)",
                    passagens.stream().filter(p -> p.portao().equals(portao)).toList(),
                    p -> List.of(String.valueOf(idDaPessoa.get(p.pessoa())), texto(DATA_HORA.format(p.quando())),
                            texto(p.sentido())));
        }
        inserir(sql, "parque.votos (pessoa_id, gato_id, aparelho, data_hora)", votos,
                v -> List.of(String.valueOf(idDaPessoa.get(v.pessoa())), String.valueOf(idDoGato.get(v.gato())),
                        texto(v.aparelho()), texto(DATA_HORA.format(v.quando()))));
        Files.writeString(arquivo, sql);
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
