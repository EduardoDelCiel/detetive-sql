# Caso 5: Nevasca no Hotel Pico Gelado

> **Atenção:** este documento conta a solução do caso 5. Quem quiser jogar não deve ler.

Sexta-feira, 18 de dezembro de 2026, no Hotel Pico Gelado, no alto da Serra Branca. Bento Valadares, o rei dos livros de mistério e dono do hotel, lança o livro novo numa festa. Às 23h10, ele sai pela Porta da Neve para a caminhada de toda noite até o Mirante do Abismo e não volta. De manhã, só há pegadas que vão até a beira do penhasco, nenhuma que volta, e o cachecol vermelho dele lá na beira.

| | |
|---|---|
| Lugar no mapa | Hotel Pico Gelado (trilha na neve com pegadas, o chalé do hotel com o telhado coberto de neve, pinheiros, neve caindo e o cachecol vermelho do Bento num monte de neve) |
| Schema no banco do caso | `hotel` (migrações `V13` e `V14` de `db/caso`) |
| Fases | 17 a 20 do jogo (`V11__caso_5.sql` de `db/sistema`) |
| Culpado | Bento Valadares, o próprio "desaparecido", com a ajuda do mordomo, Anselmo Rocha |
| Crime | Um sumiço armado: o Bento fingiu a própria morte para vender livros e enganou a família, a editora, a polícia e os leitores. Ninguém morre: até a última fase, o caso parece um acidente ou um crime |

## A história

**Abertura (ficha do caso no mapa)**

> Sexta-feira, 18 de dezembro de 2026. O Hotel Pico Gelado fica no alto da Serra Branca, a 3.200 metros, onde neva até no verão, e só se chega lá de teleférico. Nesta noite, o dono do hotel, Bento Valadares, o rei dos livros de mistério, lança o livro novo, "O Último Inverno", numa festa com a editora, uma crítica, um escritor rival e o sobrinho.
>
> Às 18h, uma nevasca fechou o teleférico, e ninguém mais desceu a montanha. Às 23h10, como fazia toda noite, o Bento saiu pela Porta da Neve para a caminhada de meia hora até o Mirante do Abismo, na beira do penhasco atrás do hotel. Ele nunca voltou.
>
> Às 7h, quando o dia clareou, o gerente Ivo viu pela janela do Saguão: pegadas na neve que vão até a beira do abismo, e nenhuma que volta. Lá na beira, o cachecol vermelho do Bento.
>
> Foi um acidente? Alguém foi atrás dele? O hotel guarda tudo: cada passagem pela Porta da Neve, a temperatura de cada sala, o medidor de neve do pátio e o Wi-Fi, que anota cada aparelho que se conecta. Você tem acesso ao banco de dados. Descubra o que aconteceu com o rei dos livros de mistério.

**O que aconteceu de verdade**

Fazia anos que os livros do Bento vendiam cada vez menos, e a editora ia encerrar o contrato. Ele teve uma ideia digna dos próprios livros: um escritor que some numa nevasca, na noite do lançamento, vira notícia no país inteiro, e o livro novo vende como nunca. Um mês antes, mudou o testamento e deixou os direitos dos livros para o mordomo, Anselmo Rocha. O combinado era dividir o dinheiro.

O Observatório fica fora do prédio, atrás do hotel, e no inverno fica trancado, com o aquecedor desligado. O Wi-Fi do hotel chega até lá, mas não chega lá fora, na neve.

| Hora | O que aconteceu |
|---|---|
| 18h00 | A nevasca fecha o teleférico. Quatro convidados fazem as fotos do lançamento na Capela, aquecida para a sessão |
| 19h30 | A Capela fecha e começa a esfriar. Começa a festa do lançamento, no Salão de Festas |
| 22h51 | A hóspede Rosa Amaral sai para fumar na varanda |
| 23h06 a 23h09 | O hóspede Hélio Barreto sai para olhar a nevasca e volta |
| 23h10 | O Bento sai pela Porta da Neve, dá a volta no hotel e se tranca no Observatório. Não volta pela porta |
| 23h12 | A Rosa volta para dentro |
| 23h14 a 23h31 | O sobrinho, Caio Valadares, vai atrás do tio para pedir dinheiro emprestado |
| 23h19 a 23h26 | A crítica Dalva Pires tira fotos da nevasca para a coluna dela no jornal |
| 23h27 a 23h52 | O escritor rival Otto Brandão, que tinha discutido com o Bento na festa, vai ver se o teleférico já desce, para ir embora |
| 23h41 | O celular do Bento se conecta ao Wi-Fi do Observatório |
| 23h43 | O Bento liga o aquecedor do Observatório. A neve forte cobre as pegadas dele |
| 23h45 a 0h08 | O funcionário Tadeu Moura confere o gerador |
| 0h45 a 1h04 | O Anselmo leva sopa e cobertores ao Observatório. O celular dele se conecta lá às 0h52 |
| 1h10 a 1h30 | A neve dá uma pausa |
| 1h18 a 1h26 | Graça Lima, da cozinha, busca lenha para o forno do pão. A neve volta à 1h40 e cobre as pegadas dela |
| 2h50 | A última medida em que nevou: a neve para de vez |
| 3h12 a 3h41 | O Anselmo calça as botas reservas do Bento, anda até o Mirante do Abismo, larga o cachecol vermelho na beira e volta de costas, pisando nas próprias pegadas |
| 6h40 | O Observatório está a 20,7 graus |
| 7h00 | O gerente Ivo Paes vê as pegadas e o cachecol pela janela do Saguão |
| depois das 7h | O Zeca Antunes limpa a neve da entrada, o Tadeu vai ver o teleférico e dois hóspedes saem para ver o estrago |

**Epílogo (só para quem resolveu)**

> Caso encerrado! O Bento Valadares está vivo. Ele passou a noite escondido no Observatório, com o aquecedor ligado, e o ajudante dele foi o mordomo, Anselmo Rocha. [...] O plano tinha dois furos. As pegadas não tinham neve dentro, e o Bento não largou o celular: passou a noite lendo as notícias sobre o próprio sumiço. [...] Quando o teleférico voltou a funcionar, a polícia subiu e encontrou o Bento enrolado num cobertor, lendo no celular a manchete: "Livro de Bento Valadares esgota em todo o país". Agora ele vai ter muito o que explicar à editora, à polícia e aos leitores. E o Anselmo pediu demissão: disse que nunca mais quer ver neve na vida.

O texto inteiro está na migração `V11__caso_5.sql`. Ele também explica por que o Caio, a Dalva e o Otto saíram atrás do Bento.

## As 4 fases

As fases ficam cada vez mais difíceis: primeiro um `WITH` que guarda uma hora, depois uma função que numera as linhas de cada grupo, depois outra que compara cada linha com a anterior, e por fim um problema em etapas, com dois `WITH` e as duas ideias juntas. A colinha de SQL do jogo ganhou uma seção para cada uma, com exemplos de uma escola, e o autocompletar sugere `ROW_NUMBER()`, `LAG(`, `OVER (`, `PARTITION BY` e `INTERVAL`.

| Fase | Título | SQL praticado | Pergunta | Resposta | Tabelas disponíveis |
|---|---|---|---|---|---|
| 17 (1 do caso) | Quem seguiu o Bento | `WITH` | Quem mais saiu para a neve até meia hora depois do Bento? | `Caio Valadares, Dalva Pires, Otto Brandão` | `pessoas`, `passagens` |
| 18 (2) | A sala que esquentou | `ROW_NUMBER` | Qual sala fechada no inverno estava acima de 15 graus às 7h? | `Observatório` | + `salas`, `temperaturas` |
| 19 (3) | A neve não mente | `LAG` | Quem saiu pela Porta da Neve depois que a neve parou de vez e antes das 7h? | `Anselmo Rocha` | + `neve` |
| 20 (4) | O aquecedor do Observatório | várias etapas com `WITH` | De quem é o aparelho que se conectou ao Wi-Fi do Observatório entre a última leitura fria e a primeira que subiu? | `Bento Valadares` | + `aparelhos`, `conexoes` |

A resposta da fase 18 é o nome de uma sala, e o jogo aceita com ou sem acento. As pistas completas e as 4 dicas de cada fase (da mais fraca até a resposta) estão em `V11__caso_5.sql`.

### Fase 1: Quem seguiu o Bento

A tabela `passagens` anota cada passagem pela Porta da Neve, a única porta do hotel aberta no inverno, com o sentido: `saída` (para a neve) ou `entrada` (de volta para dentro). O `WITH` guarda a hora em que o Bento saiu, e a consulta principal compara as outras saídas com ela:

```sql
WITH saida_do_bento AS (
    SELECT pa.data_hora AS hora
    FROM passagens pa
    JOIN pessoas p ON p.id = pa.pessoa_id
    WHERE p.nome = 'Bento Valadares'
      AND pa.sentido = 'saída'
)
SELECT p.nome, pa.data_hora
FROM passagens pa
JOIN pessoas p ON p.id = pa.pessoa_id
JOIN saida_do_bento s ON pa.data_hora > s.hora
                     AND pa.data_hora <= s.hora + INTERVAL '30 minutes'
WHERE pa.sentido = 'saída'
ORDER BY pa.data_hora;
```

| Pessoa | Saiu | Voltou | Saiu até meia hora depois do Bento? |
|---|---|---|---|
| Rosa Amaral, hóspede | 22h51 | 23h12 | não: saiu antes. Às 23h12, só estava voltando |
| Hélio Barreto, hóspede | 23h06 | 23h09 | não: saiu e voltou antes de o Bento sair |
| Bento Valadares | 23h10 | não voltou | é ele |
| **Caio Valadares**, sobrinho | 23h14 | 23h31 | sim |
| **Dalva Pires**, crítica | 23h19 | 23h26 | sim |
| **Otto Brandão**, escritor rival | 23h27 | 23h52 | sim |
| Tadeu Moura, funcionário | 23h45 | 0h08 | não: 35 minutos depois |

| Erro | Resposta errada |
|---|---|
| `>=` no lugar do `>` | 4 nomes: entra o próprio Bento |
| Sem o sentido | 4 nomes: entra a Rosa, que passou pela porta às 23h12, voltando para dentro |
| A meia hora contada a partir das 23h, e não da saída do Bento | entra o Hélio, que saiu às 23h06 e voltou antes de o Bento sair |
| Sem o fim da meia hora | 9 nomes: a madrugada e a manhã inteiras, do Tadeu e do Anselmo aos dois hóspedes que saíram depois das 7h |
| `INTERVAL 30 minutes`, sem as aspas | erro de sintaxe: o jogo explica que o tempo vai entre aspas simples, `INTERVAL '30 minutes'` |

### Fase 2: A sala que esquentou

No inverno, o Observatório, a Capela e o Solário ficam trancados, com o aquecedor desligado. O termostato de cada sala só manda a temperatura quando ela muda meio grau, ou a cada 2 horas, então nenhuma sala tem leitura às 7h em ponto: a temperatura das 7h é a da última leitura até as 7h. O `ROW_NUMBER` numera as leituras de cada sala, da mais recente para a mais antiga, e o `WITH` deixa filtrar pela posição:

```sql
WITH ultimas AS (
    SELECT sala, data_hora, graus,
           ROW_NUMBER() OVER (PARTITION BY sala ORDER BY data_hora DESC) AS posicao
    FROM temperaturas
    WHERE data_hora <= '2026-12-19 07:00'
)
SELECT u.sala, u.data_hora, u.graus
FROM ultimas u
JOIN salas s ON s.nome = u.sala
WHERE u.posicao = 1
  AND s.situacao = 'fechada no inverno'
  AND u.graus > 15;
```

| Sala fechada no inverno | Primeira leitura da noite | Última leitura até as 7h | Acima de 15 graus às 7h? |
|---|---|---|---|
| Capela | 18h05: 17,5 graus, aquecida para as fotos do lançamento | 5h50: 3,7 graus | não: fechou às 19h30 e esfriou a noite toda |
| Solário | 18h08: 1,8 graus | 6h36: 1,7 graus | não: é todo de vidro, gelou de madrugada (−0,3 grau às 4h08) e esquentou um pouco quando o sol nasceu |
| **Observatório** | 18h01: 3,4 graus | 6h40: **20,7 graus** | sim |

| Erro | Resposta errada |
|---|---|
| `ORDER BY data_hora` sem o `DESC` | a Capela: a posição 1 vira a primeira leitura da noite, às 18h05, quando a Capela estava aquecida para as fotos |
| `MAX(graus)` com `GROUP BY`, no lugar da última leitura | a Capela e o Observatório: o `MAX` pega a Capela das 18h |
| `WHERE data_hora = '2026-12-19 07:00'` | nenhuma linha: nenhum termostato mandou leitura às 7h em ponto |
| Sem o filtro das salas fechadas | 10 salas: as 9 abertas, todas aquecidas, e o Observatório |
| `WHERE posicao = 1` na mesma consulta do `ROW_NUMBER` | erro: o jogo explica que o `WHERE` não enxerga um apelido criado com `AS` e que a consulta numerada vai num `WITH` |

### Fase 3: A neve não mente

As pegadas até o abismo não têm nem um floquinho de neve dentro, então foram feitas depois que a neve parou de cair de vez. O medidor do pátio anota a altura da neve a cada 10 minutos, e o `LAG` traz a altura da medida anterior: a diferença é quanto nevou em cada 10 minutos.

| Medidas | Altura | Quanto nevou a cada 10 minutos |
|---|---|---|
| 18h00 | 62,0 cm | (a primeira medida não tem anterior: `NULL`) |
| 18h10 a 1h00 | até 112,5 cm | de 0,8 a 1,6 cm: neve forte |
| 1h10 a 1h30 | 112,5 cm | nada: a pausa |
| 1h40 a 2h50 | até 117,9 cm | de 0,4 a 0,9 cm: neve fraca |
| 3h00 a 8h00 | 117,9 cm | nada: a neve parou de vez |

A hora que importa é a da última medida em que nevou alguma coisa, 2h50. Um `WITH` calcula quanto nevou, outro guarda essa hora, e a consulta principal procura as saídas:

```sql
WITH medidas AS (
    SELECT data_hora,
           altura_cm - LAG(altura_cm) OVER (ORDER BY data_hora) AS nevou
    FROM neve
),
parou AS (
    SELECT MAX(data_hora) AS hora
    FROM medidas
    WHERE nevou > 0
)
SELECT p.nome, pa.data_hora
FROM passagens pa
JOIN pessoas p ON p.id = pa.pessoa_id
JOIN parou ON pa.data_hora > parou.hora
WHERE pa.sentido = 'saída'
  AND pa.data_hora < '2026-12-19 07:00';
```

| Pessoa | Saiu | Voltou | Com a neve já parada de vez? |
|---|---|---|---|
| Anselmo Rocha, mordomo | 0h45 | 1h04 | não: nevava forte (a sopa e os cobertores do Observatório) |
| Graça Lima, da cozinha | 1h18 | 1h26 | não: era a pausa, e a neve voltou à 1h40 e cobriu as pegadas dela |
| **Anselmo Rocha** | **3h12** | **3h41** | sim |
| Zeca Antunes, funcionário | 7h05 | 7h41 | depois das 7h: o Ivo já tinha visto as pegadas |
| Júlia Monteiro, hóspede | 7h10 | 7h23 | depois das 7h |
| Tadeu Moura, funcionário | 7h20 | 7h56 | depois das 7h |
| Eduarda Reis, hóspede | 7h23 | 7h38 | depois das 7h |

| Erro | Resposta errada |
|---|---|
| A primeira medida sem neve (`MIN(data_hora)` com `nevou = 0`) | a Graça e o Anselmo: a primeira medida sem neve é a da pausa, à 1h10 |
| Sem o limite das 7h | 5 nomes: entram o Zeca, o Tadeu e os dois hóspedes que saíram de manhã para ver o estrago |
| A última medida da tabela (`MAX(data_hora) FROM neve`), sem o `LAG` | nenhuma linha: a última medida é a das 8h |
| O `LAG` direto no `WHERE` | erro: o jogo explica que as funções com `OVER` são calculadas depois do `WHERE` e vão num `WITH` |

### Fase 4: O aquecedor do Observatório

O aquecedor do Observatório foi ligado entre a última leitura fria e a primeira que subiu. Com o `LAG`, cada leitura ganha a temperatura e a hora da anterior. O primeiro `WITH` guarda as leituras, o segundo guarda a primeira que subiu, e a consulta principal procura quem se conectou ao Wi-Fi do Observatório nesse intervalo:

```sql
WITH leituras AS (
    SELECT data_hora, graus,
           LAG(graus) OVER (ORDER BY data_hora) AS graus_antes,
           LAG(data_hora) OVER (ORDER BY data_hora) AS hora_antes
    FROM temperaturas
    WHERE sala = 'Observatório'
),
esquentou AS (
    SELECT hora_antes, data_hora
    FROM leituras
    WHERE graus > graus_antes
    ORDER BY data_hora
    LIMIT 1
)
SELECT p.nome, c.aparelho, c.data_hora
FROM conexoes c
JOIN aparelhos a ON a.codigo = c.aparelho
JOIN pessoas p ON p.id = a.pessoa_id
JOIN esquentou e ON c.data_hora > e.hora_antes
                AND c.data_hora < e.data_hora
WHERE c.sala = 'Observatório';
```

| Leituras do Observatório | Graus | |
|---|---|---|
| 18h01, 20h01 e 22h01 | 3,4, 2,9 e 2,5 | esfriando, a cada 2 horas, sem ninguém lá dentro |
| **23h45** | **3,6** | a primeira que subiu: o aquecedor foi ligado entre 22h01 e 23h45 (às 23h43) |
| 23h46 a 1h15 | de 4,2 a 20,2 | o termostato manda uma leitura a cada meio grau |
| 2h40, 4h40 e 6h40 | 20,7, 20,3 e 20,7 | o aquecedor segura uns 20 graus |

| Conexões no Observatório | Aparelho | Dono |
|---|---|---|
| **23h41** | **CEL-7316** | **Bento Valadares** |
| 0h52 | CEL-5094 | Anselmo Rocha, com a sopa e os cobertores |
| 1h02, 2h18, 3h55, 5h21, 6h47 e 7h52 | CEL-7316 | Bento Valadares, lendo as notícias sobre o próprio sumiço |

| Erro | Resposta errada |
|---|---|
| Todas as conexões do Observatório, sem o intervalo | o Anselmo e o Bento |
| O intervalo começando na primeira leitura acima de 15 graus (0h14) | o Anselmo, o primeiro a se conectar depois dela, às 0h52 |
| Sem a sala nas conexões | 45 pessoas: o hotel inteiro se conectou em algum lugar nesse intervalo |
| `LAG(graus)` sem o `OVER` | erro: o jogo explica que o `LAG` precisa do `OVER`, que diz em que ordem ler as linhas |
| Responder `CEL-7316` | o jogo avisa que a fase pede o nome do dono, e a resposta não conta como erro |

**Consulta única, para quem quiser resolver tudo de uma vez**

Em qualquer sala fechada no inverno, quem estava lá quando a temperatura subiu pela primeira vez:

```sql
WITH leituras AS (
    SELECT sala, data_hora, graus,
           LAG(graus) OVER (PARTITION BY sala ORDER BY data_hora) AS graus_antes,
           LAG(data_hora) OVER (PARTITION BY sala ORDER BY data_hora) AS hora_antes
    FROM temperaturas
),
subiu AS (
    SELECT l.sala, l.hora_antes, l.data_hora,
           ROW_NUMBER() OVER (PARTITION BY l.sala ORDER BY l.data_hora) AS vez
    FROM leituras l
    JOIN salas s ON s.nome = l.sala
    WHERE s.situacao = 'fechada no inverno'
      AND l.graus > l.graus_antes
)
SELECT DISTINCT p.nome
FROM subiu
JOIN conexoes c ON c.sala = subiu.sala
               AND c.data_hora > subiu.hora_antes
               AND c.data_hora < subiu.data_hora
JOIN aparelhos a ON a.codigo = c.aparelho
JOIN pessoas p ON p.id = a.pessoa_id
WHERE subiu.vez = 1;
```

A Capela só esfria a noite toda, e o Solário esquenta de manhã sem ninguém lá dentro: sobra o Observatório, e o Bento.

## As tabelas (schema `hotel`)

| Tabela | Colunas | O que guarda |
|---|---|---|
| `pessoas` | `id`, `nome`, `papel` | todo mundo que passou a noite no hotel, preso pela nevasca: o dono (o Bento), os convidados do lançamento, os hóspedes e os funcionários |
| `passagens` | `id`, `pessoa_id`, `sentido`, `data_hora` | cada passagem pela Porta da Neve, a única porta aberta no inverno: `saída` (para a neve) ou `entrada` (de volta para dentro) |
| `salas` | `nome`, `situacao` | as 12 salas: 9 abertas e 3 fechadas no inverno (Observatório, Capela e Solário), trancadas e com o aquecedor desligado |
| `temperaturas` | `id`, `sala`, `data_hora`, `graus` | as leituras dos termostatos: cada um manda a temperatura quando ela muda meio grau, ou a cada 2 horas, se nada muda |
| `neve` | `data_hora`, `altura_cm` | o medidor de neve do pátio: a altura da neve a cada 10 minutos, das 18h às 8h |
| `aparelhos` | `codigo`, `pessoa_id`, `tipo` | os aparelhos cadastrados no Wi-Fi do hotel (celular, notebook ou tablet), com o dono |
| `conexoes` | `id`, `aparelho`, `sala`, `data_hora` | cada vez que um aparelho se conectou ao Wi-Fi de uma sala. O Wi-Fi chega até o Observatório, mas não lá fora, na neve |

São 45 pessoas, 79 passagens, 203 leituras de temperatura, 85 medidas de neve, 72 aparelhos e 874 conexões. O jogador lê só essas tabelas (`GRANT USAGE` no schema e `SELECT` nas tabelas). O jogo põe `hotel` no `search_path` quando o caso 5 está aberto, então o jogador escreve `FROM passagens`, sem o nome do schema.

## Os dados

Os dados são gerados por `ferramentas/GeradorDoCasoDoHotel.java`, com semente fixa: rodar de novo gera exatamente o mesmo arquivo `V14__caso_5_dados_do_hotel.sql`. As idas lá fora da história, as conexões do Bento e do Anselmo e o jeito de cada sala esquentar e esfriar são escritos à mão no gerador; o resto (os 30 hóspedes de fundo, as idas para fumar na varanda ou ver a neve, a rotina da noite de cada um e as conexões dos outros aparelhos) é distração sorteada, que segue estas regras, conferidas pelo próprio gerador antes de escrever o arquivo:

1. As passagens de cada pessoa alternam saída e entrada, começando pela saída, e todo mundo volta, menos o Bento, que passa uma vez só pela porta. Duas idas da mesma pessoa têm pelo menos 15 minutos entre elas, e as idas de distração da noite terminam até as 22h50.
2. Até meia hora depois do Bento, só três pessoas saem: o Caio, a Dalva e o Otto.
3. A neve: forte até a 1h, a pausa da 1h10 à 1h30, fraca da 1h40 às 2h50 e parada depois. A altura nunca diminui.
4. Depois que a neve parou de vez, e antes das 7h, só o Anselmo sai. Desde a pausa da neve, saem só a Graça e o Anselmo.
5. Às 7h, a única sala fechada no inverno acima de 15 graus é o Observatório. Na primeira leitura da noite, é só a Capela. Nenhum termostato manda leitura às 7h em ponto.
6. O Observatório só esfria até o aquecedor, e a primeira leitura que sobe vem até 5 minutos depois de ele ser ligado.
7. No Observatório, só se conectam o celular do Bento (7 vezes) e o do Anselmo (uma vez, na hora da sopa). Entre a última leitura fria e a primeira que subiu, só o do Bento.
8. Cada pessoa tem um celular, e só um. O celular vai junto com o dono e se conecta quando ele chega a uma sala, e de novo de tempos em tempos; o notebook e o tablet ficam no quarto (a Ala Sul do dono e dos convidados, a Ala Norte dos hóspedes e a Ala dos Funcionários). Nenhum celular se conecta enquanto o dono está lá fora, a não ser no Observatório. Ninguém se conecta no Solário, nem na Capela depois das 19h30.

O teste `ResolucaoDoCasoDoHotelTests` roda as consultas de referência, as armadilhas e essas regras como o jogador (com o usuário somente leitura e o schema `hotel`) a cada build. O `PartidaCompletaTests` joga o caso 5 inteiro pela API, depois de resolver os casos 1 a 4, e confere que ele só abre depois do caso 4.
