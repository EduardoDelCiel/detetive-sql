# Dados que o caso precisa ter

> **Atenção:** este documento traz a solução do jogo.

Este é o roteiro para a etapa 3: as pessoas e os registros sem os quais o caso não fecha, e as regras que os dados de distração precisam respeitar. O resto do banco (outras pessoas, acessos, compras e depoimentos) é livre, desde que siga essas regras.

Todas as datas são de novembro de 2026. Horários escritos sem segundos valem `hh:mm:00`.

## Pessoas obrigatórias

| Nome | Crachá | Função | Equipe | Papel no caso |
|---|---|---|---|---|
| Heitor Vasconcelos | `BZ-0001` | organização | | diretor do evento, suspeito da fase 1 |
| Renata Kobayashi | `BZ-0042` | organização | | montou a sala; sobra na fase 3 e é armadilha na fase 4 |
| Fábio Nakamura | `BZ-0120` | mentor | | confirma o álibi do Otávio |
| Valdemar Rocha | `BZ-0190` | segurança | | faz as rondas; armadilha nas fases 1 e 4 |
| Otávio Prates | `BZ-0256` | mentor | | dono do crachá usado no furto; resposta da fase 2 |
| Zuleide Santos | `BZ-0315` | limpeza | | viu o pato às 22h35 |
| Cíntia Moraes | `BZ-0777` | imprensa | | fotógrafa; entrou duas vezes |
| Rogério Lins | `BZ-0779` | imprensa | | armadilha do `LIKE`; viu o adesivo na câmera |
| Larissa Monteiro | `BZ-1022` | participante | Select Club | confirma o álibi do Otávio |
| Diego Fontes | `BZ-1080` | participante | Os Nulos | influenciador; sobra na fase 3 e é armadilha na fase 4 |
| Tânia Ribeiro | `BZ-1095` | participante | Os Nulos | comprou a mochila na quarta (armadilha da fase 3) |
| Murilo Tavares | `BZ-1137` | participante | Commit Sem Push | **o culpado** |
| Júlia Prado | `BZ-1140` | participante | Commit Sem Push | colega do Murilo, com um depoimento vago |
| Paula Reis | `BZ-1150` | participante | Deu Merge | comprou a mochila na sexta, mas não almoçou no refeitório na quarta |
| Sofia Almeida | `BZ-1177` | participante | Sem WHERE | comprou a garrafa verde-limão (armadilha da fase 3) |
| Kauê Andrade | `BZ-1201` | participante | Select Club | a testemunha das 22h50 |
| Caio Mendes | `BZ-1210` | participante | Deu Merge | comprou a mochila preta (armadilha da fase 3) |
| Bianca Torres | `BZ-1290` | participante | Os Indexados | comprou a mochila às 23h15 (armadilha da fase 3) |
| Gustavo Lemos | `BZ-1333` | participante | Sem WHERE | chegou na quinta e comprou a mochila na sexta |

A equipe do evento fica com `equipe` em branco (`NULL`).

## Acessos obrigatórios

### Sala do Troféu

| Crachá (quem) | Resultado | Quando | Para quê |
|---|---|---|---|
| `BZ-0042` (Renata) | liberado | 02/11 09:10 e 14:30; 03/11 10:00 e 16:00; 04/11 09:30; 05/11 11:00 e 15:20; 06/11 10:45 | montagem da sala, antes do evento |
| `BZ-0001` (Heitor) | liberado | 09/11 08:30 | coloca o pato na vitrine |
| `BZ-0042` (Renata) | liberado | 09/11 08:32 | única visita dela na semana do evento |
| `BZ-1137` (Murilo) | liberado | 09/11 10:15; 10/11 15:40; 11/11 09:05; 12/11 11:20 e 16:45; 13/11 14:30 | as seis visitas de reconhecimento |
| `BZ-1137` (Murilo) | negado | 10/11 22:10 | descobre a regra das 22h |
| `BZ-1080` (Diego) | liberado | 09/11 14:00; 11/11 16:20 | visitas de dia |
| `BZ-1080` (Diego) | negado | 09/11 22:30; 10/11 23:10; 11/11 22:45; 12/11 22:05 e 23:40; 13/11 22:20:44 | tentou gravar à noite |
| `BZ-0190` (Valdemar) | liberado | 09/11 20:01, 22:03 e 23:58; 10/11 20:00, 22:01 e 23:59; 11/11 20:02, 22:02 e 23:57; 12/11 20:00, 22:04 e 23:58 | rondas de segunda a quinta |
| `BZ-0190` (Valdemar) | liberado | 13/11 20:59:00, 21:58:41 e 23:01:12 | rondas da sexta |
| `BZ-0315` (Zuleide) | liberado | 09/11 22:31; 10/11 22:28; 11/11 22:33; 12/11 22:30; 13/11 22:35:48 | limpeza da noite |
| `BZ-0777` (Cíntia) | liberado | 12/11 22:30; 13/11 22:07:33 e 22:12:05 | fotos |
| `BZ-0001` (Heitor) | liberado | 13/11 22:15:02 | confere a iluminação |
| `BZ-0256` (crachá do Otávio, com o Murilo) | liberado | 13/11 22:46:19 | o furto |

### Outros locais

| Crachá (quem) | Local | Quando | Para quê |
|---|---|---|---|
| `BZ-0256` (Otávio) | Portaria | 09/11 08:50; 10/11 08:55; 11/11 08:45 | uso normal antes de perder o crachá |
| `BZ-0256` (Otávio) | Laboratório 1 | 09/11 09:00 | idem |
| `BZ-0256` (Otávio) | Laboratório 2 | 11/11 10:30 | idem |
| `BZ-0256` (Otávio) | Refeitório | 11/11 12:31:07 | último uso antes do furto |
| `BZ-1177` (Sofia), `BZ-1095` (Tânia), `BZ-0042` (Renata), `BZ-1137` (Murilo), `BZ-1201` (Kauê), `BZ-1290` (Bianca), `BZ-1080` (Diego), `BZ-1210` (Caio) | Refeitório | 11/11, nesta ordem: 12:05, 12:15, 12:18, 12:24, 12:28, 12:35, 12:40, 12:50 | quem estava no almoço de quarta |
| `BZ-1150` (Paula) | Auditório | 11/11 11:00 | estava num workshop na quarta |
| `BZ-1150` (Paula) | Refeitório | 12/11 12:20; 13/11 12:10 | almoçou lá em outros dias (armadilha) |
| `BZ-1333` (Gustavo) | Portaria | 12/11 09:00 | primeiro dia dele no evento |
| `BZ-1333` (Gustavo) | Refeitório | 12/11 12:45 | armadilha |
| `BZ-1137` (Murilo) | Portaria | 13/11 08:40 | chegada |
| `BZ-1137` (Murilo) | Laboratório 3 | 13/11 08:45, 18:05 e 22:52:30 | a última é a volta depois do furto |
| `BZ-0779` (Rogério) | Sala de Imprensa | 13/11 22:25:10 | armadilha do `LIKE '%Sala%'` |
| `BZ-0042` (Renata) | Auditório | 13/11 21:40 | ensaio da cerimônia |
| `BZ-0001` (Heitor) | Auditório | 13/11 22:22 | ensaio da cerimônia |
| `BZ-1022` (Larissa) | Lounge | 13/11 21:05 | karaokê |
| `BZ-0120` (Fábio) | Lounge | 13/11 21:10 | karaokê |
| `BZ-1201` (Kauê) | Laboratório 2 | 13/11 20:30 | trabalhando antes de ir à máquina de lanches |

## Compras obrigatórias

| Pessoa | Loja | Produto | Valor (R$) | Quando |
|---|---|---|---|---|
| Murilo Tavares | Loja Oficial | Mochila Bug Zero verde-limão | 113,13 | 13/11 17:12:40 |
| Murilo Tavares | Loja Oficial | Patinho de borracha amarelo | 19,90 | 13/11 17:12:40 |
| Renata Kobayashi | Loja Oficial | Mochila Bug Zero verde-limão | 113,13 | 13/11 12:50 |
| Diego Fontes | Loja Oficial | Mochila Bug Zero verde-limão | 113,13 | 13/11 19:40 |
| Diego Fontes | Loja Oficial | Patinho de borracha amarelo | 19,90 | 11/11 10:00 |
| Paula Reis | Loja Oficial | Mochila Bug Zero verde-limão | 113,13 | 13/11 10:05 |
| Gustavo Lemos | Loja Oficial | Mochila Bug Zero verde-limão | 113,13 | 13/11 15:30 |
| Bianca Torres | Loja Oficial | Mochila Bug Zero verde-limão | 113,13 | 13/11 23:15 |
| Tânia Ribeiro | Loja Oficial | Mochila Bug Zero verde-limão | 149,90 | 11/11 09:30 |
| Caio Mendes | Loja Oficial | Mochila Bug Zero preta | 149,90 | 13/11 11:00 |
| Sofia Almeida | Loja Oficial | Garrafa Bug Zero verde-limão | 59,90 | 13/11 16:00 |
| Otávio Prates | Bar do Lounge | Suco de maracujá | 12,00 | 13/11 22:41 |
| Otávio Prates | Bar do Lounge | Pastel de queijo | 9,00 | 13/11 22:58 |

## Depoimentos obrigatórios

| Pessoa | Quando | Texto |
|---|---|---|
| Valdemar Rocha | 13/11 23:10 | Na ronda das 22h, passei lá às 21h58 e o pato estava no pedestal. Tirei até foto para o grupo da segurança. Na ronda das 23h, às 23h01, só tinha um patinho de borracha amarelo no lugar e um bilhete escrito "Quack." |
| Heitor Vasconcelos | 13/11 23:15 | Passei na sala às 22h15 para conferir a iluminação da vitrine para as fotos da cerimônia. Estava tudo perfeito. Vocês sabem quanto vale o seguro desse pato? Oitenta mil reais! |
| Cíntia Moraes | 13/11 23:20 | Entrei às 22h07 para fotografar o pato para o telão da cerimônia e voltei às 22h12 porque esqueci a tampa da lente. Ele estava lá nas duas vezes. |
| Zuleide Santos | 13/11 23:25 | Entrei às 22h35 para limpar a redoma, como faço toda noite. O pato estava lá, brilhando. Eu até dei boa noite pra ele. |
| Otávio Prates | 13/11 23:40 | Eu? Passei a noite no karaokê do Lounge, desde as 21h. Cantei Evidências às 22h45, pode perguntar pra qualquer um. |
| Rogério Lins | 13/11 23:50 | Às 23h05 fui fotografar o pedestal vazio e reparei que a câmera do corredor estava com um adesivo do Bug Zero colado na lente. |
| Kauê Andrade | 14/11 00:15 | Às 22h50 fui à máquina de lanches do 2º andar e cruzei com alguém de capuz descendo a escada com uma mochila verde-limão da Loja Oficial. A etiqueta amarela da promoção de Sexta-feira 13 ainda estava pendurada, e a mochila parecia bem pesada. Não vi o rosto. |
| Murilo Tavares | 14/11 00:30 | Passei a noite inteira no Laboratório 3 tentando fazer o deploy funcionar. Não saí de lá nem pra ir ao banheiro. |
| Larissa Monteiro | 14/11 00:40 | Às 22h45 o Otávio estava cantando Evidências no karaokê. Desafinado, mas estava. |
| Diego Fontes | 14/11 00:50 | Eu só queria gravar um reels com o pato à meia-noite da sexta-feira 13! Tentei a semana toda depois das 22h e a porta nunca abria. Comprei até a mochila verde-limão pra combinar com o meu canal. |
| Fábio Nakamura | 14/11 01:00 | O Otávio não largou o microfone das 22h30 às 23h. Ninguém sai do karaokê no meio de Evidências. |
| Júlia Prado | 14/11 01:20 | Lá pelas 22h40 alguém do nosso time saiu para buscar café. Não lembro quem, eu estava concentrada no código. |
| Otávio Prates | 14/11 08:10 | Lembrei de uma coisa: meu crachá sumiu na quarta, no almoço do refeitório, entre meio-dia e uma hora. Como o pessoal da portaria me conhece, fui entrando sem ele e esqueci de avisar. |
| Renata Kobayashi | 14/11 08:30 | Montei aquela vitrine na semana passada, com estas mãos. Na sexta à noite eu estava no Auditório ensaiando a cerimônia com a equipe técnica até as 23h30. |
| Sofia Almeida | 14/11 09:00 | Esqueci minha mochila azul no Auditório na quinta. Alguém viu? |

## Regras para os dados de distração

O banco final deve ter bem mais registros que os acima, para que o jogador precise filtrar. Os registros extras não podem mudar nenhuma resposta:

1. Na Sala do Troféu, em 13/11 entre 22:00 e 23:00, não entra mais nenhum acesso além dos listados. Nenhum acesso pode cair exatamente às 22:00:00 ou às 23:00:00.
2. Participantes (`BZ-1xxx`) nunca recebem `liberado` na Sala do Troféu fora das 08:00 às 21:59. A equipe do evento (`BZ-0xxx`) nunca recebe `negado`.
3. O crachá `BZ-0256` não tem nenhum acesso entre 11/11 12:31:07 e 13/11 22:46:19.
4. Murilo, Diego e Renata não ganham nenhum acesso extra à Sala do Troféu.
5. Ninguém mais compra a mochila verde-limão em 13/11 antes das 22:50 tendo entrado no Refeitório em 11/11, em qualquer horário. Assim a resposta da fase 3 não depende da janela de horário que o jogador escolher para o almoço.
6. O preço 113,13 só aparece na mochila verde-limão vendida em 13/11.
7. Nenhum depoimento extra pode contradizer a linha do tempo nem descrever uma mochila verde-limão perto da sala. Nenhum texto diz quem é o culpado.
8. Os nomes completos são únicos.

## Consultas de conferência

Depois de carregar os dados na etapa 3, rode estas consultas. Rode também as consultas de referência e as armadilhas de [02-fases.md](02-fases.md): os resultados precisam ser os mesmos da documentação.

```sql
-- Regra 1: deve voltar exatamente BZ-0001, BZ-0256, BZ-0315 e BZ-0777
SELECT DISTINCT cracha
FROM acessos
WHERE local = 'Sala do Troféu' AND resultado = 'liberado'
  AND data_hora BETWEEN '2026-11-13 22:00' AND '2026-11-13 23:00';

-- Regra 2: deve dar 0
SELECT COUNT(*)
FROM acessos
WHERE cracha LIKE 'BZ-1%' AND local = 'Sala do Troféu' AND resultado = 'liberado'
  AND (data_hora::time < '08:00' OR data_hora::time >= '22:00');

-- Regra 3: deve dar 0
SELECT COUNT(*)
FROM acessos
WHERE cracha = 'BZ-0256'
  AND data_hora > '2026-11-11 12:31:07' AND data_hora < '2026-11-13 22:46:19';

-- Regra 5: deve voltar só Diego Fontes, Murilo Tavares e Renata Kobayashi
SELECT DISTINCT p.nome
FROM compras c
JOIN pessoas p ON p.id = c.pessoa_id
WHERE c.produto = 'Mochila Bug Zero verde-limão'
  AND c.data_hora >= '2026-11-13' AND c.data_hora < '2026-11-13 22:50'
  AND p.cracha IN (SELECT cracha FROM acessos
                   WHERE local = 'Refeitório' AND data_hora::date = '2026-11-11');

-- Regra 6: deve dar 0
SELECT COUNT(*)
FROM compras
WHERE valor = 113.13
  AND NOT (produto = 'Mochila Bug Zero verde-limão' AND data_hora::date = '2026-11-13');
```

## Cardápio das lojas

Para criar as compras de distração.

| Loja | Produto | Preço (R$) |
|---|---|---|
| Loja Oficial | Mochila Bug Zero verde-limão | 149,90 (113,13 só em 13/11) |
| Loja Oficial | Mochila Bug Zero preta | 149,90 |
| Loja Oficial | Mochila Bug Zero roxa | 149,90 |
| Loja Oficial | Garrafa Bug Zero verde-limão | 59,90 |
| Loja Oficial | Camiseta Bug Zero | 79,90 |
| Loja Oficial | Caneca Bug Zero | 39,90 |
| Loja Oficial | Patinho de borracha amarelo | 19,90 |
| Loja Oficial | Kit de adesivos Bug Zero | 9,90 |
| Lanchonete | Café | 6,00 |
| Lanchonete | Pão de queijo | 7,00 |
| Lanchonete | Coxinha | 8,50 |
| Lanchonete | Refrigerante | 7,00 |
| Bar do Lounge | Suco de maracujá | 12,00 |
| Bar do Lounge | Pastel de queijo | 9,00 |
| Bar do Lounge | Água | 4,00 |

A Loja Oficial abre das 9h às 20h. Na sexta, véspera da final, fica aberta até a meia-noite.

## Volume sugerido

| Tabela | Linhas | Por quê |
|---|---|---|
| `pessoas` | 70 a 80 | cerca de 55 participantes em 12 equipes e uns 20 da equipe do evento |
| `acessos` | 2.000 a 3.000 | duas semanas de portas abrindo; bem mais que o limite de linhas por consulta, então `SELECT *` não resolve |
| `depoimentos` | 30 a 40 | dá para ler tudo, mas com várias pistas falsas no meio |
| `compras` | 300 a 500 | lanches, café e lembrancinhas a semana inteira |

Nomes de equipes que ainda estão livres: Loop Infinito, Rollback, Chave Estrangeira, Os Normalizados, Café com Bug, Ctrl+Z.
