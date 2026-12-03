# Caso 2: Cadê o Pipoca?

> **Atenção:** este documento conta a solução do caso 2. Quem quiser jogar não deve ler.

Domingo, 22 de novembro de 2026, no Parque Girassol, durante a Feira dos Bichanos. O Pipoca, gato favorito ao título de Gato Mais Fofo do Ano, some da caixa de transporte na Tenda dos Gatos entre 15h e 15h20. A final é às 18h.

| | |
|---|---|
| Lugar no mapa | Parque Girassol (caminho de terra, tenda, roda-gigante e balões) |
| Schema no banco do caso | `parque` (migrações `V7` e `V8` de `db/caso`) |
| Fases | 5 a 8 do jogo (`V8__caso_2.sql` de `db/sistema`) |
| Culpada | Regina Albuquerque, dona da Duquesa |
| Crime | Furto de gato (leve, de brincadeira: o Pipoca fica bem e ganha a final) |

## A história

**Abertura (ficha do caso no mapa)**

> Domingo, 22 de novembro de 2026. O Parque Girassol está lotado para a Feira dos Bichanos: barracas, roda-gigante, o Urso Bolota dando tchau para as crianças e, às 18h, a final do concurso mais disputado da cidade, o Gato Mais Fofo do Ano.
>
> O favorito é o Pipoca, um gato laranja de bigode torto e 40 mil seguidores. Às 15h, a dona dele, Ivone Bastos, deixou o Pipoca cochilando na caixa de transporte, na Tenda dos Gatos, e foi comprar pipoca. Quando voltou, às 15h20, a caixa estava aberta. E vazia.
>
> Mas o parque guarda tudo: os posts da feira na rede social, a escala dos funcionários, as catracas dos dois portões e os votos do público no app. Você tem acesso ao banco de dados. Encontre o Pipoca antes da final.

**O que aconteceu de verdade**

A Duquesa, persa branca da Regina Albuquerque, sempre fica em segundo, atrás do Pipoca. No domingo, a Tenda dos Gatos ficou sem funcionário das 15h às 15h30 (o intervalo da Sônia, na escala). Às 15h12, a fotógrafa Cíntia Moraes postou a última foto do Pipoca dormindo, com o Urso Bolota do lado. Às 15h14, a Regina, de chapéu e óculos escuros, já com o Pipoca numa cesta de piquenique, pagou 50 reais para o Urso Bolota levar a "cesta surpresa" até o portão. Dentro da fantasia estava o Juca Pereira, que não sabia do gato. A Regina pegou a cesta no portão, saiu pelo Portão Norte às 15h27, deixou o Pipoca no carro e voltou pelo Portão Sul às 15h52. Durante o dia, votou na Duquesa de seis aparelhos diferentes.

**Epílogo (só para quem resolveu)**

> Caso encerrado! A culpada é Regina Albuquerque, dona da Duquesa. [...] O Pipoca foi encontrado no estacionamento, dormindo na cesta, em cima da mantinha da Duquesa e cercado de petiscos. A final atrasou meia hora. O Pipoca ganhou de novo, e a Duquesa ficou em segundo... de novo.

O texto inteiro está na migração `V8__caso_2.sql`.

## As 4 fases

As fases ficam cada vez mais difíceis: uma tabela, depois um `JOIN` com horário, depois duas tabelas que precisam virar uma só, e por fim contagem por grupo com filtro no grupo.

| Fase | Título | SQL praticado | Pergunta | Resposta | Tabelas disponíveis |
|---|---|---|---|---|---|
| 5 (1 do caso) | A última foto | `ILIKE`, `ORDER BY` e `LIMIT` | Quem postou a última foto do Pipoca antes do sumiço? | `Cíntia Moraes` | `posts` |
| 6 (2) | O urso na foto | `JOIN` com horários | Quem estava dentro da fantasia do Urso Bolota na hora da foto? | `Juca Pereira` | `posts`, `pessoas`, `escala` |
| 7 (3) | A cesta de piquenique | `UNION` | Quem saiu do parque entre 15h25 e 15h35? | `Carla Dutra, Henrique Sá, Osvaldo Brito, Regina Albuquerque` | + `catraca_norte`, `catraca_sul` |
| 8 (4) | Um voto, muitos celulares | `COUNT(DISTINCT)` e `HAVING` | Entre essas pessoas, quem votou de mais de um aparelho? | `Regina Albuquerque` | + `votos`, `gatos` |

As pistas completas e as 4 dicas de cada fase (da mais fraca até a resposta) estão em `V8__caso_2.sql`.

### Fase 1: A última foto

Os fãs escrevem a hashtag de vários jeitos: `#PipocaOGato`, `#pipocaogato`, `#PIPOCAOGATO`, `#PipocaoGato`.

```sql
SELECT autor, data_hora, texto
FROM posts
WHERE texto ILIKE '%#pipocaogato%'
  AND data_hora < '2026-11-22 15:20'
ORDER BY data_hora DESC
LIMIT 1;
```

**Armadilhas**

| Erro | Resposta errada |
|---|---|
| `LIKE '%#PipocaOGato%'`, que liga para maiúsculas | Bruna Teles (15h06) |
| `ILIKE '%pipoca%'`, que pega a pipoca de comer | Rodrigo Saraiva (15h15) |
| Sem o limite de horário | um post de depois do sumiço |

### Fase 2: O urso na foto

```sql
SELECT p.nome, e.inicio, e.fim
FROM escala e
JOIN pessoas p ON p.id = e.pessoa_id
WHERE e.posto = 'Urso Bolota'
  AND '2026-11-22 15:12:30' BETWEEN e.inicio AND e.fim;
```

**Armadilha:** a feira teve dois dias. Quem compara só a hora (`e.inicio::time`) encontra também o Tiago Moura, que vestiu a fantasia das 13h às 16h, mas no sábado.

| Turnos do Urso Bolota | Sábado, 21/11 | Domingo, 22/11 |
|---|---|---|
| Fernanda Lima | 10h às 12h30 | 10h às 12h30 |
| Tiago Moura | 13h às 16h | 16h às 19h |
| Juca Pereira | 16h30 às 19h | **13h às 15h30** |

### Fase 3: A cesta de piquenique

Cada portão tem a sua catraca, e cada catraca grava numa tabela. O `UNION` junta as duas.

```sql
SELECT p.nome, c.data_hora
FROM (
  SELECT pessoa_id, data_hora, sentido FROM catraca_norte
  UNION ALL
  SELECT pessoa_id, data_hora, sentido FROM catraca_sul
) c
JOIN pessoas p ON p.id = c.pessoa_id
WHERE c.sentido = 'saída'
  AND c.data_hora BETWEEN '2026-11-22 15:25' AND '2026-11-22 15:35'
ORDER BY c.data_hora;
```

| Hora (domingo) | Portão | Pessoa | Sentido | Papel no caso |
|---|---|---|---|---|
| 15:24:20 | Sul | Silvana Prates | saída | fora do horário, por 40 segundos |
| 15:26:12 | Sul | Carla Dutra | saída | suspeita |
| 15:27:40 | Norte | **Regina Albuquerque** | saída | a culpada, com a cesta |
| 15:29:10 | Norte | Patrícia Gomes | entrada | entrando, não saindo |
| 15:31:05 | Norte | Osvaldo Brito | saída | suspeito (foi buscar a escova no carro) |
| 15:31:40 | Sul | Hugo Dantas | entrada | entrando, não saindo |
| 15:33:50 | Sul | Henrique Sá | saída | suspeito |
| 15:36:30 | Norte | Juliano Rocha | saída | fora do horário |

**Armadilhas**

| Erro | Resposta errada |
|---|---|
| Uma catraca só | Osvaldo e Regina (Norte), ou Carla e Henrique (Sul) |
| Sem filtrar `sentido = 'saída'` | entram a Patrícia Gomes e o Hugo Dantas |
| Só a hora, sem a data | entram a Valéria Jardim (15h27) e o Teodoro Bento (15h32), que saíram no sábado |
| Janela mais larga, de 15h20 às 15h40 | entram a Silvana Prates e o Juliano Rocha |

### Fase 4: Um voto, muitos celulares

A regra do app: cada pessoa vota de um aparelho só.

```sql
SELECT p.nome, COUNT(DISTINCT v.aparelho) AS aparelhos
FROM votos v
JOIN pessoas p ON p.id = v.pessoa_id
WHERE p.nome IN ('Carla Dutra', 'Henrique Sá', 'Osvaldo Brito', 'Regina Albuquerque')
GROUP BY p.nome
HAVING COUNT(DISTINCT v.aparelho) > 1;
```

| Suspeito | Votos | Aparelhos |
|---|---|---|
| **Regina Albuquerque** | 6, todos na Duquesa | **6** |
| Osvaldo Brito | 9, no Biscoito | 1 |
| Henrique Sá | 2, no Pipoca | 1 |
| Carla Dutra | 1, no Mingau | 1 |

**Armadilhas**

| Erro | Resposta errada |
|---|---|
| `COUNT(*)` em vez de `COUNT(DISTINCT aparelho)` | Osvaldo Brito, que votou 9 vezes do mesmo celular |
| Sem ficar só com os suspeitos da fase 3 | Bruna Teles, do fã-clube, que votou no Pipoca de 7 aparelhos, mas não saiu do parque |

**Consulta única, para quem quiser resolver tudo de uma vez**

```sql
WITH saiu_com_a_cesta AS (
  SELECT pessoa_id FROM catraca_norte
  WHERE sentido = 'saída' AND data_hora BETWEEN '2026-11-22 15:25' AND '2026-11-22 15:35'
  UNION
  SELECT pessoa_id FROM catraca_sul
  WHERE sentido = 'saída' AND data_hora BETWEEN '2026-11-22 15:25' AND '2026-11-22 15:35'
)
SELECT p.nome
FROM votos v
JOIN pessoas p ON p.id = v.pessoa_id
WHERE v.pessoa_id IN (SELECT pessoa_id FROM saiu_com_a_cesta)
GROUP BY p.nome
HAVING COUNT(DISTINCT v.aparelho) > 1;
```

## As tabelas (schema `parque`)

| Tabela | Colunas | O que guarda |
|---|---|---|
| `pessoas` | `id`, `nome`, `papel` | todo mundo da feira: visitante, dono de gato, funcionário, jurado, imprensa ou organização |
| `gatos` | `id`, `nome`, `raca`, `cor`, `dono_id` | os 10 gatos do concurso |
| `posts` | `id`, `autor`, `data_hora`, `texto`, `curtidas` | posts da rede social com `#FeiraDosBichanos`; o autor é o nome, como aparece na rede |
| `escala` | `id`, `pessoa_id`, `posto`, `inicio`, `fim` | os turnos dos funcionários |
| `catraca_norte`, `catraca_sul` | `id`, `pessoa_id`, `data_hora`, `sentido` | cada passagem por um portão: `entrada` ou `saída` |
| `votos` | `id`, `pessoa_id`, `gato_id`, `aparelho`, `data_hora` | os votos do público no app, no domingo |

O jogador lê só essas tabelas (`GRANT USAGE` no schema e `SELECT` nas tabelas). O jogo põe `parque` no `search_path` quando o caso 2 está aberto, então o jogador escreve `FROM pessoas`, sem o nome do schema.

## Os dados

Os dados são gerados por `ferramentas/GeradorDoCasoDoParque.java`, com semente fixa: rodar de novo gera exatamente o mesmo arquivo `V8__caso_2_dados_do_parque.sql`. Os registros da história são escritos à mão no gerador; o resto (visitantes, posts, passagens e votos) é distração sorteada, que segue estas regras:

1. Perto do sumiço (domingo, 14h45 às 15h20), só os posts da história falam de pipoca, de qualquer jeito.
2. Das 14h30 às 15h45 de domingo, o Urso Bolota só aparece na foto da Cíntia: ele estava levando a cesta, longe da roda-gigante.
3. Perto da hora da cesta (domingo, 15h15 às 15h45, e sábado, 15h20 às 15h40), só passam pelas catracas as pessoas da história. Ninguém passa nos minutos das pontas (15h25 e 15h35), então `BETWEEN`, `>` e `>=` dão a mesma resposta.
4. Cada aparelho é de uma pessoa só. Algumas pessoas de fundo votam de dois aparelhos (celular e tablet), mas nenhuma é suspeita.
5. Coerência: em cada dia, cada pessoa primeiro entra e depois sai, alternando; ninguém posta de fora do parque; os funcionários estão no parque durante o turno inteiro; ninguém repete o mesmo post no mesmo dia.

O teste `ResolucaoDoCasoDoParqueTests` roda as consultas de referência, as armadilhas e essas regras como o jogador (com o usuário somente leitura e o schema `parque`) a cada build. O `PartidaCompletaTests` joga o caso 2 inteiro pela API, depois de resolver o caso 1.
