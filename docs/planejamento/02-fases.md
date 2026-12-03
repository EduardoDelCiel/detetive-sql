# As 4 fases

> **Atenção:** este documento traz as respostas do jogo.

Cada fase mostra uma pista, libera algumas tabelas e espera uma resposta. As consultas de referência e as armadilhas abaixo foram testadas em PostgreSQL 16 com os registros de [04-dados-do-caso.md](04-dados-do-caso.md).

| Fase | Título | SQL praticado | Pergunta | Resposta | Tabelas disponíveis |
|---|---|---|---|---|---|
| 1 | A porta que lembra de tudo | `WHERE` | Quais crachás entraram na sala entre 22h e 23h? | `BZ-0001, BZ-0256, BZ-0315, BZ-0777` | `acessos` |
| 2 | Cada um com sua versão | `JOIN` | De quem é o crachá que o ladrão usou? | `Otávio Prates` | `acessos`, `pessoas`, `depoimentos` |
| 3 | A mochila verde-limão | datas e subconsultas | Quem pode ter comprado aquela mochila e estava no refeitório quando o crachá sumiu? | `Diego Fontes, Murilo Tavares, Renata Kobayashi` | as quatro |
| 4 | Quem rondava o pato | `GROUP BY` | Quem esteve mais vezes na sala na semana do evento? | `Murilo Tavares` | as quatro |

## Fase 1: A porta que lembra de tudo

**SQL praticado:** `WHERE` com várias condições, intervalo de datas e texto exato.

**Pista (texto do jogo)**

> Na ronda das 22h, o Pato de Ouro estava no pedestal. Na ronda das 23h, tinha sumido. A fechadura da Sala do Troféu registra todo crachá que encosta na porta, até quem foi barrado. Quais crachás entraram de verdade na sala entre 22h e 23h da sexta-feira, 13/11/2026?
>
> Responda com os códigos dos crachás, separados por vírgula.
>
> Dica: os nomes dos locais têm acento. Veja como estão escritos com `SELECT DISTINCT local FROM acessos;`

**Consulta de referência**

```sql
SELECT cracha, data_hora
FROM acessos
WHERE local = 'Sala do Troféu'
  AND resultado = 'liberado'
  AND data_hora BETWEEN '2026-11-13 22:00' AND '2026-11-13 23:00'
ORDER BY data_hora;
```

Volta com 5 linhas e 4 crachás, porque a Cíntia entrou duas vezes.

**Resposta:** `BZ-0001, BZ-0256, BZ-0315, BZ-0777`, em qualquer ordem.

**Armadilhas**

| Erro | O que acontece |
|---|---|
| Filtrar só o horário, sem a data (`data_hora::time BETWEEN '22:00' AND '23:00'`) | entram as rondas das outras noites, e aparece o `BZ-0190` do segurança |
| Usar `EXTRACT(HOUR FROM data_hora) BETWEEN 22 AND 23` | o filtro vai até 23h59 e pega a ronda das 23h01 (`BZ-0190`) |
| Esquecer `resultado = 'liberado'` | aparece o `BZ-1080`, que foi barrado às 22h20 |
| Usar `local LIKE '%Sala%'` | entra a Sala de Imprensa, e aparece o `BZ-0779` |
| Escrever `'Sala do Trofeu'`, sem acento | nenhuma linha |
| Comparar `data_hora = '2026-11-13'` | nenhuma linha, porque compara com a meia-noite |

## Fase 2: Cada um com sua versão

**SQL praticado:** `JOIN` entre três tabelas, com chaves diferentes.

**Pista (texto do jogo)**

> Crachá não é pessoa. Descubra de quem é cada crachá da fase anterior e leia o que essas pessoas contaram à segurança. Um desses crachás não estava com o dono naquela noite. De quem é o crachá que o ladrão usou?
>
> Responda com o nome completo do dono do crachá.

**O que o jogador precisa perceber**

- `acessos` só conhece o crachá. O nome vem de `acessos.cracha = pessoas.cracha`, e o depoimento vem de `depoimentos.pessoa_id = pessoas.id`.
- A Zuleide viu o pato às 22h35. Depois dela, só um crachá entrou na sala: o `BZ-0256`, às 22h46.
- O dono do `BZ-0256`, Otávio, estava no karaokê, e duas pessoas confirmam. No segundo depoimento, ele conta que perdeu o crachá na quarta.

Há dois caminhos para a resposta: a linha do tempo da Zuleide ou o depoimento do próprio Otávio. Os dois levam ao mesmo nome.

**Consulta de referência**

```sql
SELECT a.data_hora AS entrada, p.nome, p.funcao, d.texto
FROM acessos a
JOIN pessoas p     ON p.cracha = a.cracha
JOIN depoimentos d ON d.pessoa_id = p.id
WHERE a.local = 'Sala do Troféu'
  AND a.resultado = 'liberado'
  AND a.data_hora BETWEEN '2026-11-13 22:00' AND '2026-11-13 23:00'
ORDER BY a.data_hora, d.data_hora;
```

**Resposta:** `Otávio Prates`

**Armadilhas**

| Erro | O que acontece |
|---|---|
| Juntar `acessos.id = pessoas.id` | a consulta volta vazia, porque o número do acesso não tem nada a ver com o da pessoa |
| Filtrar os depoimentos só da sexta | some o depoimento das 8h10 de sábado em que o Otávio fala do crachá; ainda dá para resolver pela linha do tempo |
| Ler todos os depoimentos sem filtrar | dá para resolver, mas são dezenas de textos, com pistas falsas no meio |

## Fase 3: A mochila verde-limão

**SQL praticado:** intervalos de data e hora, e subconsulta com `IN`.

**Pista (texto do jogo)**

> Às 22h50, uma testemunha cruzou com alguém carregando uma mochila recém-comprada perto da Sala do Troféu. Encontre o depoimento dela. Quem pode ter comprado aquela mochila e também estava no refeitório quando o crachá do Otávio sumiu?
>
> Responda com os nomes completos, separados por vírgula.

**O que o jogador precisa perceber**

1. O depoimento do Kauê (`texto ILIKE '%mochila%'`) descreve a mochila: verde-limão, da Loja Oficial, com a etiqueta da promoção de Sexta-feira 13.
2. A promoção só existiu na sexta, 13/11. Nesse dia, a mochila custou R$ 113,13 em vez de R$ 149,90.
3. A mochila foi vista às 22h50, então foi comprada antes disso.
4. O Otávio disse que perdeu o crachá no almoço de quarta, 11/11, entre meio-dia e uma hora, no refeitório.

**Consulta de referência**

```sql
SELECT p.nome, c.data_hora AS comprou_em
FROM compras c
JOIN pessoas p ON p.id = c.pessoa_id
WHERE c.produto = 'Mochila Bug Zero verde-limão'
  AND c.data_hora >= '2026-11-13'
  AND c.data_hora <  '2026-11-13 22:50'
  AND p.cracha IN (
        SELECT cracha
        FROM acessos
        WHERE local = 'Refeitório'
          AND data_hora BETWEEN '2026-11-11 12:00' AND '2026-11-11 13:00'
      )
ORDER BY p.nome;
```

Outro caminho que também funciona: trocar os filtros de produto e de dia por `c.valor = 113.13`, o preço da promoção, mantendo o limite das 22h50.

**Resposta:** `Diego Fontes, Murilo Tavares, Renata Kobayashi`, em qualquer ordem.

**Armadilhas**

| Erro | O que acontece |
|---|---|
| Comparar `data_hora = '2026-11-13'` | nenhuma linha |
| Usar `data_hora::date = '2026-11-13'`, sem o limite das 22h50 | entra a Bianca Torres, que comprou às 23h15 |
| Não filtrar a sexta | entram a Tânia Ribeiro e a Letícia Campos, que compraram a mochila antes da sexta, a preço cheio |
| Aceitar o refeitório em qualquer dia | entram Paula Reis e Gustavo Lemos, que almoçaram lá em outros dias |
| Usar `produto ILIKE '%mochila%'` | entra o Caio Mendes, que comprou a mochila preta |
| Usar `produto ILIKE '%verde-limão%'` | entram a Sofia Almeida e o Wesley Amaral, que compraram uma garrafa verde-limão |
| Não usar a subconsulta | sobram cinco compradores, e não três |

## Fase 4: Quem rondava o pato

**SQL praticado:** `GROUP BY` com `COUNT`, filtros antes do agrupamento e `ORDER BY`.

**Pista (texto do jogo)**

> Quem planeja um furto costuma visitar o local antes. Entre os suspeitos que sobraram, quem esteve mais vezes na Sala do Troféu durante a semana do evento?
>
> Responda com o nome completo do culpado.

**Consulta de referência**

```sql
SELECT p.nome, COUNT(*) AS visitas
FROM acessos a
JOIN pessoas p ON p.cracha = a.cracha
WHERE a.local = 'Sala do Troféu'
  AND a.resultado = 'liberado'
  AND a.data_hora >= '2026-11-09'
  AND a.data_hora <  '2026-11-16'
  AND p.nome IN ('Diego Fontes', 'Murilo Tavares', 'Renata Kobayashi')
GROUP BY p.nome
ORDER BY visitas DESC;
```

Resultado: Murilo 6, Diego 2, Renata 1.

**Resposta:** `Murilo Tavares`

**Armadilhas**

| Erro | O que acontece |
|---|---|
| Contar também as tentativas negadas | Diego fica com 8 e passa o Murilo, que fica com 7 |
| Não filtrar a semana do evento | Renata fica com 9, por causa da montagem da sala de 2 a 6/11 |
| Não restringir aos três suspeitos | o primeiro da lista é o segurança Valdemar, com 15 rondas |

## Bônus: uma consulta que resolve o caso inteiro

Boa para mostrar no post do LinkedIn.

```sql
SELECT p.nome, COUNT(*) AS visitas
FROM acessos a
JOIN pessoas p ON p.cracha = a.cracha
WHERE a.local = 'Sala do Troféu'
  AND a.resultado = 'liberado'
  AND a.data_hora >= '2026-11-09' AND a.data_hora < '2026-11-16'
  AND p.id IN (SELECT pessoa_id
               FROM compras
               WHERE produto = 'Mochila Bug Zero verde-limão'
                 AND data_hora >= '2026-11-13' AND data_hora < '2026-11-13 22:50')
  AND p.cracha IN (SELECT cracha
                   FROM acessos
                   WHERE local = 'Refeitório'
                     AND data_hora BETWEEN '2026-11-11 12:00' AND '2026-11-11 13:00')
GROUP BY p.nome
ORDER BY visitas DESC
LIMIT 1;
```

## Como conferir as respostas

Regras para a etapa 5, em `POST /respostas`:

- Antes de comparar, tirar os espaços das pontas, juntar espaços repetidos e ignorar maiúsculas, minúsculas e acentos. Assim, `otavio prates` vale o mesmo que `Otávio Prates`.
- Nas fases 1 e 3, a resposta é uma lista separada por vírgulas. A ordem não importa e itens repetidos contam uma vez. Só está certa com exatamente os itens esperados, sem faltar nem sobrar nenhum.
- Na fase 1, aceitar o código com ou sem o prefixo `BZ-`.
- Nas fases 2 e 4, pedir o nome completo.

Forma canônica de cada resposta, depois de normalizar e ordenar:

| Fase | Forma canônica |
|---|---|
| 1 | `0001,0256,0315,0777` |
| 2 | `otavio prates` |
| 3 | `diego fontes,murilo tavares,renata kobayashi` |
| 4 | `murilo tavares` |
