# Etapa 1: Planejamento

> **Atenção:** estes documentos contam a solução do caso. Quem quiser jogar não deve ler.

| Tarefa da planilha | Pronto quando | Onde está |
|---|---|---|
| Escrever a história: crime, suspeitos, culpado e solução | Resumo de 1 página com o culpado definido | [01-historia.md](01-historia.md) |
| Definir as 4 fases: pista, resposta e conceito de SQL | 4 pistas com as respostas anotadas | [02-fases.md](02-fases.md) |
| Desenhar as tabelas do caso (pessoas, acessos, depoimentos, compras) | Diagrama com colunas e chaves | [03-tabelas.md](03-tabelas.md) |

O arquivo [04-dados-do-caso.md](04-dados-do-caso.md) completa o pacote: lista as pessoas e os registros sem os quais o caso não fecha, e as regras que os dados de distração precisam seguir. É o roteiro da etapa 3.

## A campanha

O jogo virou uma campanha de casos em sequência, cada um com 4 fases cada vez mais difíceis: o caso seguinte só abre para quem resolveu o anterior. Os documentos 01 a 04 são do caso 1. Cada caso seguinte tem um documento só, com a história, as fases, as armadilhas e as regras dos dados.

| Caso | Lugar | SQL praticado | Documento |
|---|---|---|---|
| 1. O sumiço do troféu | Bug Zero | `WHERE`, `JOIN`, subconsultas, `GROUP BY` | 01 a 04 |
| 2. Cadê o Pipoca? | Parque Girassol | `ILIKE`/`ORDER BY`/`LIMIT`, `JOIN` com horários, `UNION`, `COUNT(DISTINCT)`/`HAVING` | [05-caso-2-cade-o-pipoca.md](05-caso-2-cade-o-pipoca.md) |
| 3. O Fantasma do Museu | Museu Monteverde | `EXCEPT`, `IS NULL`, `LEFT JOIN`, `INTERSECT` | [06-caso-3-o-fantasma-do-museu.md](06-caso-3-o-fantasma-do-museu.md) |
| 4. Morte no Expresso Aurora | Expresso Aurora | a mesma tabela em dois `JOIN`s, `NOT EXISTS`, `EXISTS`, self join | [07-caso-4-morte-no-expresso-aurora.md](07-caso-4-morte-no-expresso-aurora.md) |
| 5. Nevasca no Hotel Pico Gelado | Hotel Pico Gelado | `WITH`, `ROW_NUMBER`, `LAG`, várias etapas com `WITH` | [08-caso-5-nevasca-no-hotel-pico-gelado.md](08-caso-5-nevasca-no-hotel-pico-gelado.md) |

## O caso em 30 segundos

O Pato de Ouro, troféu do hackathon Bug Zero, some na sexta-feira, 13 de novembro de 2026, entre 22h e 23h. No lugar, alguém deixou um patinho de borracha comum e um bilhete: "Quack."

O culpado é Murilo Tavares, um participante cujo projeto não compilava: sem troféu, sem cerimônia, e mais um dia de prazo. Ele achou o crachá de um mentor no refeitório e usou esse crachá para entrar na sala à noite, quando o dele não abria a porta.

| Fase | SQL praticado | Resposta |
|---|---|---|
| 1 | `WHERE` | `BZ-0001, BZ-0256, BZ-0315, BZ-0777` |
| 2 | `JOIN` | `Otávio Prates` |
| 3 | datas e subconsultas | `Diego Fontes, Murilo Tavares, Renata Kobayashi` |
| 4 | `GROUP BY` | `Murilo Tavares` |

## Decisões

- **O crime continua sendo um furto.** As quatro fases do documento original foram pensadas para ele. Para a história ficar mais rica, entram crimes leves: ficar com um crachá achado, usar o crachá de outra pessoa e tapar uma câmera.
- **A tabela `acessos` registra o crachá, não a pessoa.** É isso que permite o furto com o crachá de outra pessoa, e obriga o jogador a juntar tabelas por uma chave que não é o `id`.
- **Crachás de participantes só abrem a Sala do Troféu das 8h às 22h.** Isso explica por que o culpado precisava de um crachá da equipe do evento e cria as tentativas negadas, que viram armadilha nas fases 1 e 4.
- **Cada fase tem armadilhas para quem filtra mal.** Esquecer a data, contar tentativas negadas ou usar um `LIKE` largo demais leva a uma resposta errada, e não a um erro de SQL.
- **Formato das respostas.** Na fase 1, códigos de crachá, porque o jogador ainda não juntou as tabelas para chegar aos nomes. Nas outras fases, nomes completos.

## Como foi validado

O desenho foi testado num protótipo em PostgreSQL 16 com as 19 pessoas e todos os registros de [04-dados-do-caso.md](04-dados-do-caso.md):

- as consultas de referência das quatro fases e a consulta bônus dão exatamente as respostas documentadas;
- 12 consultas com erros comuns das fases 1, 3 e 4 chegam todas a uma resposta errada;
- as consultas de conferência de [04-dados-do-caso.md](04-dados-do-caso.md) passam.

Na etapa 3, os dados viraram migrações do Flyway, já com as distrações, e o teste `ResolucaoDoCasoTests` passou a rodar essas mesmas consultas no banco de verdade a cada build.

## Sugestões para as próximas etapas

Não são decisões: ficam para a dupla combinar.

- **Etapa 4:** limitar cada resultado a 200 linhas. Como `acessos` terá milhares de linhas, `SELECT * FROM acessos` não resolve nada e o jogador precisa filtrar.
- **Etapa 5:** guardar as respostas como hash SHA-256 da forma canônica, que está em [02-fases.md](02-fases.md). O repositório é público, e uma migração com as respostas em texto deixaria tudo à mostra.
- **Etapas 5 e 7:** somar 1 minuto ao tempo do ranking a cada resposta errada, para ninguém resolver chutando nomes.
- **Etapa 6:** o texto de abertura e o de encerramento estão em [01-historia.md](01-historia.md). As tabelas disponíveis de cada fase servem para a tela mostrar o esquema aos poucos. O usuário somente leitura continua podendo consultar as quatro tabelas, e isso não atrapalha: as respostas não ficam no banco do caso e as fases são liberadas em ordem.
