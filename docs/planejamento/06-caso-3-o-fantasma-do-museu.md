# Caso 3: O Fantasma do Museu

> **Atenção:** este documento conta a solução do caso 3. Quem quiser jogar não deve ler.

Sábado, 28 de novembro de 2026, no Museu Monteverde, depois da Noite das Lendas. Às 2h13 da madrugada de domingo, o vigia vê um fantasma no corredor. De manhã, a perita do seguro descobre que A Dama de Azul, pintada em 1887, a joia do museu, é uma cópia.

| | |
|---|---|
| Lugar no mapa | Museu Monteverde (caminho de pedras, colunas, escadaria, o fantasma na porta e A Dama de Azul num cavalete) |
| Schema no banco do caso | `museu` (migrações `V9` e `V10` de `db/caso`) |
| Fases | 9 a 12 do jogo (`V9__caso_3.sql` de `db/sistema`) |
| Culpado | Lúcio Vilela, copista |
| Crime | Troca de um quadro por uma cópia (leve, de brincadeira: o original volta para a parede no mesmo dia) |

## A história

**Abertura (ficha do caso no mapa)**

> Sábado, 28 de novembro de 2026. O Museu Monteverde, num casarão de 1880, fecha as portas às 22h, depois da Noite das Lendas: uma visita no escuro, à luz de lanternas, que conta a história da Condessa Leonor. Dizem que o fantasma dela anda pelos corredores de madrugada, procurando o próprio retrato: A Dama de Azul, pintado em 1887, a joia do museu.
>
> Às 2h13, o vigia, seu Ademar, viu uma figura branca flutuando no corredor, com uma luz na mão. Ele correu para a guarita, trancou a porta e só saiu quando o dia clareou. De manhã, tudo parecia no lugar. Até que a perita do seguro olhou A Dama de Azul de perto: o quadro na parede é uma cópia. O original sumiu.
>
> Fantasma não troca quadro. Mas o museu guarda tudo: as análises das tintas, as lanternas da Noite das Lendas, os sensores das salas e a ronda do vigia. Você tem acesso ao banco de dados. Descubra quem é o fantasma.

**O que aconteceu de verdade**

Desde 1º de setembro, o Lúcio Vilela copiava A Dama de Azul todo dia, na frente do quadro, com cadastro de copista até 30 de novembro. Ele apostou com a turma do curso de pintura que ninguém ia notar a troca. No dia 3 de novembro, comprou na Casa das Tintas, a loja em frente ao museu, uma tela de 73 x 92 cm, o tamanho exato do original (a única vendida no mês). Nos dias 5 e 19, comprou azul ftalocianina para o vestido e a fita da Dama.

No sábado, pegou a lanterna 37 às 18h52, na Noite das Lendas, e não devolveu. Escondeu-se no Ateliê, onde os copistas guardam as telas, debaixo de um lençol branco. O vigia, seu Ademar, passou pelo Ateliê nas rondas das 23h, da 0h e da 1h, e o sensor não percebeu nada: quem fica parado não aparece. À 1h41, o Lúcio saiu com a cópia, passou pelo Corredor e, das 1h44 às 2h12, trocou os quadros na Sala Azul. Às 2h13, voltando com o original embrulhado no lençol e a lanterna na mão, deu de cara com o seu Ademar, que terminava a ronda das 2h no Corredor. O vigia correu para a guarita e não fez as rondas das 3h, 4h e 5h. O Lúcio escondeu o original no Ateliê, voltou à Sala Azul para acertar a moldura e se escondeu de novo no Ateliê. Às 7h, com os sensores já desligados, saiu pela porta dos fundos com a equipe da limpeza.

**Epílogo (só para quem resolveu)**

> Caso encerrado! O fantasma é Lúcio Vilela, copista. [...] Só errou num detalhe: o azul. A Condessa foi pintada em 1887 com azul-da-prússia. O Lúcio usou azul ftalocianina, que só foi inventado em 1935. [...] A cópia agora fica na entrada do museu, com uma plaquinha: "A cópia que quase enganou todo mundo". E o seu Ademar? Continua jurando que viu a Condessa.

O texto inteiro está na migração `V9__caso_3.sql`.

## As 4 fases

As fases ficam cada vez mais difíceis: duas listas da mesma tabela comparadas, depois o valor vazio, depois um `JOIN` que precisa guardar quem ficou sem par, e por fim três listas de tabelas diferentes cruzadas.

| Fase | Título | SQL praticado | Pergunta | Resposta | Tabelas disponíveis |
|---|---|---|---|---|---|
| 9 (1 do caso) | O azul que não existia | `EXCEPT` | Que pigmento aparece no quadro de hoje e não aparecia na Dama de Azul de 2019? | `azul ftalocianina` | `amostras` |
| 10 (2) | Uma luz no escuro | `IS NULL` | Quem não devolveu a lanterna no sábado, 28/11? | `Iolanda Sarmento, Lúcio Vilela, Norma Valim` | + `lanternas`, `pessoas` |
| 11 (3) | Os passos do fantasma | `LEFT JOIN` | Na madrugada de domingo, em que sala o fantasma se mexeu pela primeira vez? | `Ateliê` | + `sensores`, `rondas` |
| 12 (4) | Três pistas, um fantasma | `INTERSECT` | Quem não devolveu a lanterna, comprou azul ftalocianina e está no cadastro de copistas da Dama de Azul? | `Lúcio Vilela` | + `vendas`, `copistas` |

Nas fases 9 e 11, a resposta é um texto da tabela (o pigmento e a sala). Como toda resposta, ela é comparada sem acento e sem maiúsculas: `Ateliê`, `atelie` e `ATELIÊ` valem igual. As pistas completas e as 4 dicas de cada fase (da mais fraca até a resposta) estão em `V9__caso_3.sql`.

### Fase 1: O azul que não existia

Em março de 2019, numa restauração, um laboratório analisou a Dama de Azul parte por parte (14 amostras) e o Retrato do Barão. Hoje, a perita analisou de novo os dois e também a Vista do Porto.

```sql
SELECT pigmento FROM amostras
WHERE obra = 'A Dama de Azul' AND data = '2026-11-29'
EXCEPT
SELECT pigmento FROM amostras
WHERE obra = 'A Dama de Azul' AND data < '2026-01-01';
```

| Parte da Dama | Em 2019 | Hoje |
|---|---|---|
| vestido (corpete), vestido (saia), vestido (manga), fita do cabelo | azul-da-prússia | **azul ftalocianina** |
| as outras 10 partes | iguais | iguais |

**Armadilhas**

| Erro | Resposta errada |
|---|---|
| `EXCEPT` na ordem trocada | azul-da-prússia, o azul de 2019, que sumiu do quadro de hoje |
| Sem filtrar a obra | 6 pigmentos: entram as tintas da Vista do Porto (amarelo de cádmio, azul cerúleo, azul ultramar, branco de zinco e verde viridiana), que não foi analisada em 2019 |
| A obra só na consulta de baixo | 7 pigmentos: entra também o terra de sombra do Retrato do Barão |
| `UNION` em vez de `EXCEPT` | os 9 pigmentos da Dama, dos dois anos juntos |

A obra só na consulta de cima também resolve: o azul ftalocianina não aparece em nenhum quadro de 2019.

### Fase 2: Uma luz no escuro

```sql
SELECT p.nome, l.lanterna, l.retirada
FROM lanternas l
JOIN pessoas p ON p.id = l.pessoa_id
WHERE l.devolucao IS NULL
  AND l.retirada >= '2026-11-28';
```

| Sábado | Lanterna | Pessoa | Papel no caso |
|---|---|---|---|
| 7/11 | 53 | Edmundo Saldanha | perdeu a lanterna num sábado anterior |
| 14/11 | 19 | Vânia Calado | perdeu a lanterna num sábado anterior |
| 21/11 | 44 | Rômulo Bastião | perdeu a lanterna num sábado anterior |
| 28/11 | 12 | Norma Valim | comprou azul ftalocianina, mas não é copista |
| 28/11 | 25 | Iolanda Sarmento | copista da Dama, mas pinta com azul-da-prússia |
| 28/11 | 37 | **Lúcio Vilela** | o fantasma |

**Armadilhas**

| Erro | Resposta errada |
|---|---|
| `devolucao = NULL` | nenhuma linha: nada é igual a `NULL`. O jogo mostra uma dica que explica o `IS NULL` |
| Sem a data | 6 nomes: entram o Edmundo, a Vânia e o Rômulo |
| `retirada BETWEEN '2026-11-28' AND '2026-11-28'` | nenhuma linha: a data sozinha é a meia-noite em ponto |

### Fase 3: Os passos do fantasma

Os sensores percebem quem se mexe, das 22h30 às 6h58. O vigia confere uma sala de cada vez, uma ronda por hora, e a tabela `rondas` guarda de que horas até que horas ele ficou em cada sala. Um movimento numa sala enquanto o vigia está nela é do vigia. O `LEFT JOIN` junta cada movimento com a ronda da mesma sala, no mesmo horário, e guarda os movimentos sem par, com as colunas da ronda vazias.

```sql
SELECT s.sala, s.data_hora
FROM sensores s
LEFT JOIN rondas r ON r.sala = s.sala
                  AND s.data_hora BETWEEN r.inicio AND r.fim
WHERE r.id IS NULL
  AND s.data_hora >= '2026-11-29'
ORDER BY s.data_hora;
```

São 25 movimentos sem ronda na madrugada de domingo:

| Horário | Sala | O que foi |
|---|---|---|
| 1:41:12 a 1:43:31 | **Ateliê** (3) | o fantasma sai do esconderijo com a cópia |
| 1:44:09 | Corredor | a caminho da Sala Azul |
| 1:44:41 a 2:11:58 | Sala Azul (9) | a troca dos quadros |
| 2:13:31 e 2:13:57 | Escadaria e Hall | o seu Ademar correndo para a guarita: a ronda dele no Corredor acabou às 2:13:15 |
| 2:13:58 e 2:15:20 | Ateliê (2) | o fantasma esconde o original |
| 2:19:20 | Corredor | |
| 2:19:45 a 2:34:01 | Sala Azul (4) | volta para acertar a moldura |
| 2:37:26 | Corredor | |
| 2:38:10 e 2:39:55 | Ateliê (2) | se esconde de novo e não se mexe mais |

Os dois movimentos do fantasma no Corredor às 2:12:40 e 2:13:05 caem dentro da ronda do vigia e não aparecem: é o encontro dos dois. Na noite do crime, o vigia fez as rondas das 23h, 0h e 1h, parte da ronda das 2h (7 salas, do Hall ao Corredor) e a das 6h.

**Armadilhas**

| Erro | Resposta errada |
|---|---|
| Sem a data | Capela, às 3h41 da madrugada de sexta (27/11): um morcego |
| Desde o sábado (`>= '2026-11-28'`) | Biblioteca, às 4h12 da madrugada de sábado: a cortina de uma janela aberta |
| `JOIN` em vez de `LEFT JOIN` | Hall, à 0h01: um movimento do próprio vigia, na ronda da meia-noite |
| `LEFT JOIN` só pela sala, sem o horário | nenhuma linha: todo movimento acha alguma ronda da mesma sala |
| A sala com mais movimentos sem ronda | Sala Azul: onde ele trocou os quadros, e não onde se escondeu |

### Fase 4: Três pistas, um fantasma

```sql
SELECT p.nome FROM lanternas l JOIN pessoas p ON p.id = l.pessoa_id
WHERE l.devolucao IS NULL AND l.retirada >= '2026-11-28'
INTERSECT
SELECT p.nome FROM vendas v JOIN pessoas p ON p.id = v.pessoa_id
WHERE v.produto LIKE '%ftalocianina%'
INTERSECT
SELECT p.nome FROM copistas c JOIN pessoas p ON p.id = c.pessoa_id
WHERE c.obra = 'A Dama de Azul';
```

| Pessoa | Não devolveu a lanterna no sábado | Comprou azul ftalocianina | Copista da Dama de Azul |
|---|---|---|---|
| **Lúcio Vilela** | sim (lanterna 37) | sim (5/11 e 19/11) | sim (1/9 a 30/11) |
| Norma Valim | sim (lanterna 12) | sim (20/11) | não |
| Iolanda Sarmento | sim (lanterna 25) | não: comprou azul-da-prússia (9/11) | sim (2/11 a 29/1) |
| Gaspar Moreno | não: devolveu às 21h52 | sim (12/11) | sim (5/10 a 18/12) |
| Plínio Werneck, Selma Dorneles, Túlio Gusmão | não | sim | não |
| Wilma Teodoro | não | não | sim, mas em 2025 |

**Armadilhas**

| Erro | Resposta errada |
|---|---|
| Duas listas só | sobram duas pessoas: Lúcio e Norma (lanterna e azul), Lúcio e Iolanda (lanterna e cadastro) ou Lúcio e Gaspar (azul e cadastro) |
| `LIKE '%azul%'` em vez do azul ftalocianina | entra a Iolanda, que comprou azul-da-prússia |
| `UNION` em vez de `INTERSECT` | 8 pessoas: todo mundo das três listas |

Esquecer a data da lanterna ou a obra do cadastro não muda a resposta: quem perdeu a lanterna em outro sábado não comprou o azul, e a Norma não é copista.

**Consulta única, para quem quiser resolver tudo de uma vez**

O pigmento da fase 1 vira o filtro das vendas da fase 4:

```sql
WITH pigmento_da_copia AS (
  SELECT pigmento FROM amostras WHERE obra = 'A Dama de Azul' AND data = '2026-11-29'
  EXCEPT
  SELECT pigmento FROM amostras WHERE obra = 'A Dama de Azul' AND data < '2026-01-01'
)
SELECT p.nome FROM lanternas l JOIN pessoas p ON p.id = l.pessoa_id
WHERE l.devolucao IS NULL AND l.retirada >= '2026-11-28'
INTERSECT
SELECT p.nome FROM vendas v JOIN pessoas p ON p.id = v.pessoa_id
WHERE v.produto LIKE '%' || (SELECT pigmento FROM pigmento_da_copia) || '%'
INTERSECT
SELECT p.nome FROM copistas c JOIN pessoas p ON p.id = c.pessoa_id
WHERE c.obra = 'A Dama de Azul';
```

## As tabelas (schema `museu`)

| Tabela | Colunas | O que guarda |
|---|---|---|
| `pessoas` | `id`, `nome`, `papel` | todo mundo dos registros do museu e da Casa das Tintas: público, copista, funcionário ou imprensa |
| `amostras` | `id`, `obra`, `data`, `parte`, `pigmento` | as análises das tintas: uma linha por parte de quadro analisada |
| `lanternas` | `id`, `lanterna`, `pessoa_id`, `retirada`, `devolucao` | as lanternas da Noite das Lendas, nos 4 sábados de novembro; `devolucao` vazia (`NULL`) quando a lanterna não voltou |
| `sensores` | `id`, `sala`, `data_hora` | cada movimento que os sensores das 11 salas perceberam, das 22h30 às 6h58, nas noites de quinta, sexta e sábado |
| `rondas` | `id`, `pessoa_id`, `sala`, `inicio`, `fim` | a ronda do vigia, sala por sala, uma por hora, das 23h às 6h |
| `vendas` | `id`, `pessoa_id`, `produto`, `quantidade`, `data_hora` | as vendas de novembro da Casa das Tintas, a loja de material de pintura em frente ao museu |
| `copistas` | `id`, `pessoa_id`, `obra`, `inicio`, `fim` | o cadastro de quem pode copiar cada obra, de que dia até que dia |

O jogador lê só essas tabelas (`GRANT USAGE` no schema e `SELECT` nas tabelas). O jogo põe `museu` no `search_path` quando o caso 3 está aberto, então o jogador escreve `FROM lanternas`, sem o nome do schema.

## Os dados

Os dados são gerados por `ferramentas/GeradorDoCasoDoMuseu.java`, com semente fixa: rodar de novo gera exatamente o mesmo arquivo `V10__caso_3_dados_do_museu.sql`. Os registros da história são escritos à mão no gerador; o resto (visitantes, lanternas, rondas, movimentos do vigia e vendas) é distração sorteada, que segue estas regras, conferidas pelo próprio gerador antes de escrever o arquivo:

1. Sem ronda, sobram só 30 movimentos: os 25 da madrugada de domingo, os 3 do morcego da Capela (sexta, 3h41) e os 2 da cortina da Biblioteca (sábado, 4h12). Todos os outros são do vigia, dentro da ronda. Nenhum movimento fica fora do horário dos sensores.
2. Seis lanternas não voltaram: uma em cada sábado anterior e três no dia 28. Nenhuma delas foi emprestada de novo.
3. Só seis pessoas compraram azul ftalocianina em novembro, todas da história. Só o Lúcio comprou a tela de 73 x 92 cm.
4. Da Dama de Azul, só as 4 partes azuis mudaram de 2019 para hoje. O Retrato do Barão de hoje é igual ao de 2019, e a Vista do Porto só foi analisada hoje.
5. Coerência: cada lanterna sai uma vez por noite, cada pessoa pega uma só, e só nos sábados; a Casa das Tintas não abre no domingo; o vigia confere uma sala de cada vez; depois do susto, o seu Ademar ficou na guarita até a ronda das 6h; na noite de quinta, quem fez a ronda foi o Nilton Barcelos.

O teste `ResolucaoDoCasoDoMuseuTests` roda as consultas de referência, as armadilhas e essas regras como o jogador (com o usuário somente leitura e o schema `museu`) a cada build. O `PartidaCompletaTests` joga o caso 3 inteiro pela API, depois de resolver os casos 1 e 2.
