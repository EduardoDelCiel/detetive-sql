# Caso 4: Morte no Expresso Aurora

> **Atenção:** este documento conta a solução do caso 4. Quem quiser jogar não deve ler.

Sábado, 5 de dezembro de 2026, a bordo do Expresso Aurora, o trem noturno de Vila Serena a Porto Dourado. Augusto Pimenta, o Rei do Chocolate, comemora os 40 anos do Bombom Aurora com os convidados. Às 6h30 de domingo, o comissário o encontra morto na cabine 7, envenenado pelo chocolate quente da noite. A porta abre com cartão, e só ele e o comissário entraram ali.

| | |
|---|---|
| Lugar no mapa | Expresso Aurora (caminho de trilhos, a estação com o relógio, o trem e o relógio de bolso do Augusto num poste da plataforma) |
| Schema no banco do caso | `trem` (migrações `V11` e `V12` de `db/caso`) |
| Fases | 13 a 16 do jogo (`V10__caso_4.sql` de `db/sistema`) |
| Culpada | Celeste Andrade, a confeiteira que criou o Bombom Aurora |
| Crime | Assassinato por envenenamento, contado como nos romances de detetive: um mistério de quarto trancado, sem violência na tela |

## A história

**Abertura (ficha do caso no mapa)**

> Sábado, 5 de dezembro de 2026. O Expresso Aurora, o trem noturno mais elegante do país, sai de Vila Serena às 19h e chega a Porto Dourado às 7h da manhã. A bordo, Augusto Pimenta, o Rei do Chocolate, comemora os 40 anos do Bombom Aurora, o doce mais famoso da Chocolates Pimenta, com os convidados que ele chamou para a viagem.
>
> Às 6h30 de domingo, o comissário Tobias bateu na cabine 7 para acordar o Augusto. Ninguém respondeu. Ele abriu a porta com o cartão-mestre e encontrou o Rei do Chocolate caído no chão, sem vida. Otávio Rangel, um médico que viajava no trem, não teve dúvida: veneno, misturado no chocolate quente que o Augusto pediu à noite. O relógio dele quebrou na queda e parou às 22h12.
>
> O mistério: a porta da cabine 7 abre com cartão, e a fechadura anota cada entrada. Ninguém além do Augusto e do comissário entrou ali. Mas o trem guarda tudo: os bilhetes, as paradas, o consumo no vagão-restaurante, os pedidos das cabines e o registro das fechaduras. Você tem acesso ao banco de dados. Descubra quem matou o Rei do Chocolate.

**O que aconteceu de verdade**

Em 1986, a Celeste Andrade era confeiteira da Chocolates Pimenta e inventou o Bombom Aurora numa viagem no próprio Expresso Aurora. O Augusto registrou a receita no nome dele e ficou famoso. Quarenta anos depois, convidou a Celeste para a festa, como "a primeira funcionária da empresa".

No embarque, a Celeste pediu ao Rodrigo Pimenta, sobrinho do Augusto, para trocar de cabine: disse que a 8 ficava mais perto do vagão-restaurante, e que andar no trem balançando era difícil na idade dela. O chefe do trem, Valdomiro Teles, reprogramou os cartões: o da Celeste passou a abrir a 8, e o do Rodrigo, a 11. Os bilhetes continuaram com a cabine original. A cabine 8 divide uma porta interna com a 7, sem fechadura de cartão, só com um trinco de cada lado, e o Augusto nunca passava o trinco: achava que o sobrinho estava do outro lado.

| Hora | O que aconteceu |
|---|---|
| 19h00 | O trem sai de Vila Serena |
| 19h06 e 19h08 | O Augusto abre a cabine 7, e a Celeste, a 8 |
| 19h30 a 21h30 | Jantar da festa no vagão-restaurante. O Tobias arruma as camas, uma cabine a cada 3 minutos |
| 20h40 | Campo Alegre: o advogado Fausto Lemos desce, e o chocolatier rival Bruno Kessler sobe |
| 21h28 | A Celeste entra na cabine 8 e espera |
| 21h32 | O Augusto volta para a cabine 7 |
| 21h45min10s | O Augusto pede um chocolate quente |
| 21h51min25s | O Tobias abre a cabine 7 com o cartão-mestre e, às 21h51min40s, entrega o chocolate. O Augusto toma o primeiro gole na frente dele |
| logo depois das 22h | O Augusto entra no chuveiro. A Celeste passa pela porta interna e põe o veneno no chocolate |
| 22h12 | No Túnel da Serra, o Augusto toma o resto e cai. O relógio quebra e para |
| 22h35 | A Celeste toma um chá de hortelã no vagão-restaurante, na frente de todo mundo |
| 23h40 | Serra Azul: a filha do Augusto, Helena Pimenta, sobe |
| 23h52 | A Celeste volta para a cabine 8 |
| 6h20 | O Tobias leva o café da manhã da Celeste na cabine 8 |
| 6h30 | O Tobias abre a cabine 7 e encontra o Augusto |

**Epílogo (só para quem resolveu)**

> Caso encerrado! Quem matou o Rei do Chocolate foi Celeste Andrade, a confeiteira que criou o Bombom Aurora. [...] Só que a fechadura da cabine 8 anotou o cartão dela às 21h28, e ninguém mais entrou ali antes da morte. [...] Hoje, a caixa do Bombom Aurora conta a história verdadeira: "Criado por Celeste Andrade, em 1986". E o Rodrigo nunca mais aceitou trocar de lugar com ninguém, nem no cinema.

O texto inteiro está na migração `V10__caso_4.sql`.

## As 4 fases

As fases ficam cada vez mais difíceis: uma tabela que entra duas vezes no `JOIN`, depois uma consulta dentro da outra que procura o que não existe, depois a mesma ideia comparando duas tabelas, e por fim uma tabela juntada com ela mesma.

| Fase | Título | SQL praticado | Pergunta | Resposta | Tabelas disponíveis |
|---|---|---|---|---|---|
| 13 (1 do caso) | A bordo do Expresso | a mesma tabela em dois `JOIN`s | Dos convidados do Augusto, quem estava a bordo às 22h12? | `Bruno Kessler, Celeste Andrade, Lívia Prado, Rodrigo Pimenta, Vera Matos` | `pessoas`, `bilhetes`, `paradas` |
| 14 (2) | Quem não tem álibi | `NOT EXISTS` | Dos convidados a bordo, quem não pagou nada no vagão-restaurante entre a entrega do chocolate e a morte? | `Celeste Andrade, Lívia Prado, Rodrigo Pimenta` | + `consumos`, `pedidos` |
| 15 (3) | Os cartões trocados | `EXISTS` | Quais convidados abriram uma cabine diferente da que está no bilhete? | `Celeste Andrade, Rodrigo Pimenta` | + `fechaduras` |
| 16 (4) | A porta entre as cabines | self join | Qual cabine divide a porta interna com a 7, e quem foi a última pessoa a entrar nela antes da morte? | `Celeste Andrade` | + `cabines` |

As pistas completas e as 4 dicas de cada fase (da mais fraca até a resposta) estão em `V10__caso_4.sql`.

### Fase 1: A bordo do Expresso

O trem para em cinco estações. Na primeira não há chegada, e na última não há partida: essas colunas ficam vazias (`NULL`).

| Estação | Chegada | Partida |
|---|---|---|
| Vila Serena | | sáb 19h00 |
| Campo Alegre | sáb 20h40 | sáb 20h50 |
| Serra Azul | sáb 23h30 | sáb 23h40 |
| Rio Fundo | dom 2h10 | dom 2h15 |
| Porto Dourado | dom 7h00 | |

Cada bilhete tem duas estações, então `paradas` entra duas vezes, com um apelido para cada papel:

```sql
SELECT p.nome
FROM bilhetes b
JOIN pessoas p ON p.id = b.pessoa_id
JOIN paradas embarque ON embarque.estacao = b.origem
JOIN paradas desembarque ON desembarque.estacao = b.destino
WHERE p.papel = 'convidado'
  AND embarque.partida <= '2026-12-05 22:12'
  AND desembarque.chegada >= '2026-12-05 22:12';
```

| Convidado | Trecho | Cabine do bilhete | A bordo às 22h12? |
|---|---|---|---|
| Celeste Andrade | Vila Serena → Porto Dourado | 11 | sim |
| Rodrigo Pimenta, sobrinho do Augusto | Vila Serena → Porto Dourado | 8 | sim |
| Lívia Prado | Vila Serena → Porto Dourado | 10 | sim |
| Vera Matos | Vila Serena → Porto Dourado | 9 | sim |
| Bruno Kessler, chocolatier rival | Campo Alegre → Porto Dourado | 3 | sim |
| Fausto Lemos, advogado | Vila Serena → Campo Alegre | poltrona | não: desceu às 20h40 |
| Helena Pimenta, filha do Augusto | Serra Azul → Porto Dourado | 6 | não: subiu às 23h40 |

O Augusto também está a bordo, mas o papel dele é `anfitrião`, não `convidado`.

| Erro | Resposta errada |
|---|---|
| Só o embarque (`embarque.partida <= 22:12`) | 6 nomes: entra o Fausto |
| Só o desembarque (`desembarque.chegada >= 22:12`) | 6 nomes: entra a Helena |
| A chegada da estação de embarque, no lugar da partida | só o Bruno: em Vila Serena a chegada é `NULL`, e quem embarcou lá some |
| Sem o papel | 60 pessoas: o trem inteiro |

### Fase 2: Quem não tem álibi

O Tobias viu o Augusto tomar o primeiro gole, então o veneno entrou depois da entrega, que está em `pedidos` (21h51min40s), e antes da morte (22h12). Quem pagou alguma coisa no vagão-restaurante nesse intervalo tem álibi.

```sql
SELECT p.nome
FROM pessoas p
WHERE p.nome IN ('Bruno Kessler', 'Celeste Andrade', 'Lívia Prado',
                 'Rodrigo Pimenta', 'Vera Matos')
  AND NOT EXISTS (
      SELECT 1 FROM consumos c
      WHERE c.pessoa_id = p.id
        AND c.data_hora BETWEEN '2026-12-05 21:51:40' AND '2026-12-05 22:12'
  );
```

| Convidado | Consumos da noite | Álibi? |
|---|---|---|
| Bruno Kessler | 21h05, 21h55 e 22h06 | sim |
| Vera Matos | 19h50 e 21h58 | sim |
| Lívia Prado | 19h49 e 21h48min30s (antes da entrega) | não |
| Rodrigo Pimenta | 19h52, 21h15 e 22h40 | não |
| **Celeste Andrade** | 19h45, 21h10 e 22h35 (depois da morte) | não |

| Erro | Resposta errada |
|---|---|
| `NOT IN (SELECT pessoa_id FROM consumos ...)` | nenhuma linha: um consumo pago em dinheiro, às 22h03, deixa um `NULL` na lista. O jogo mostra uma dica que explica o `NOT EXISTS` |
| O intervalo começando no pedido (21h45), e não na entrega | sobram só a Celeste e o Rodrigo: a água da Lívia, às 21h48, vira álibi |
| `EXISTS` no lugar do `NOT EXISTS` | o Bruno e a Vera, que têm álibi |
| Sem o filtro de quem estava a bordo | 5 nomes: entram o Fausto e a Helena, que não estavam no trem às 22h12 |
| Sem a cabine no `pedidos` | a entrega errada: a cabine 13 também pediu um chocolate quente, entregue às 22h47, depois da morte. Com o intervalo de 22h47 a 22h12, o `BETWEEN` não acha nada, e os 5 convidados ficam sem álibi |

### Fase 3: Os cartões trocados

A fechadura anota o dono de cada cartão que abre a porta. No embarque, cada passageiro recebe o cartão da cabine do bilhete, mas o chefe do trem reprogramou alguns.

```sql
SELECT p.nome
FROM pessoas p
JOIN bilhetes b ON b.pessoa_id = p.id
WHERE p.papel = 'convidado'
  AND EXISTS (
      SELECT 1 FROM fechaduras f
      WHERE f.pessoa_id = p.id
        AND f.cabine <> b.cabine
  );
```

| Pessoa | Cabine do bilhete | Cabine que o cartão abre |
|---|---|---|
| **Celeste Andrade** | 11 | 8 |
| Rodrigo Pimenta | 8 | 11 |
| Ernesto Guimarães (passageiro) | 15 | 16 |
| Judite Siqueira (passageira) | 16 | 15 |

| Erro | Resposta errada |
|---|---|
| Sem o papel | 4 nomes: entra o outro par que trocou de cabine, no vagão 3 |
| `=` no lugar do `<>` | o Bruno, a Helena, a Lívia e a Vera: quem abriu a cabine do próprio bilhete |
| `JOIN` com `fechaduras` em vez de `EXISTS`, sem `DISTINCT` | a Celeste e o Rodrigo três vezes cada: uma linha por porta aberta |

### Fase 4: A porta entre as cabines

Duas cabines vizinhas dividem uma porta interna, e a tabela `cabines` dá o mesmo código (`P1` a `P12`) às duas. A tabela entra duas vezes: uma é a cabine 7, a outra é a vizinha.

```sql
SELECT vizinha.numero, p.nome, f.data_hora
FROM cabines c
JOIN cabines vizinha ON vizinha.porta_interna = c.porta_interna
                    AND vizinha.numero <> c.numero
JOIN fechaduras f ON f.cabine = vizinha.numero
JOIN pessoas p ON p.id = f.pessoa_id
WHERE c.numero = 7
  AND f.data_hora < '2026-12-05 22:12'
ORDER BY f.data_hora DESC
LIMIT 1;
```

| Hora | Cabine 7 | Cabine 8 |
|---|---|---|
| 19h06 | Augusto | |
| 19h08 | | Celeste |
| 20h00 e 20h03 | Tobias (arrumação das camas) | Tobias (arrumação das camas) |
| 21h28 | | **Celeste** |
| 21h32 | Augusto | |
| 21h51 | Tobias (o chocolate) | |
| 23h52 | | Celeste |
| 6h20 | | Tobias (o café da manhã) |
| 6h30 | Tobias (encontra o Augusto) | |

| Erro | Resposta errada |
|---|---|
| Sem o `<>` | a própria cabine 7 entra, e o último a entrar é o Tobias, com o chocolate, às 21h51 |
| Sem a hora da morte | o Tobias, com o café da manhã, às 6h20 |
| A cabine 8 pelo bilhete | o Rodrigo, que dormiu na 11 |
| Só as aberturas entre a entrega e a morte | nenhuma linha: a Celeste já estava lá dentro desde as 21h28 |

**Consulta única, para quem quiser resolver tudo de uma vez**

A bordo, sem álibi e com o cartão da cabine vizinha da 7, no lugar da do bilhete:

```sql
WITH a_bordo AS (
  SELECT p.id, p.nome, b.cabine
  FROM bilhetes b
  JOIN pessoas p ON p.id = b.pessoa_id
  JOIN paradas embarque ON embarque.estacao = b.origem
  JOIN paradas desembarque ON desembarque.estacao = b.destino
  WHERE p.papel = 'convidado'
    AND embarque.partida <= '2026-12-05 22:12'
    AND desembarque.chegada >= '2026-12-05 22:12'
)
SELECT a.nome FROM a_bordo a
WHERE NOT EXISTS (SELECT 1 FROM consumos c
                  WHERE c.pessoa_id = a.id
                    AND c.data_hora BETWEEN '2026-12-05 21:51:40' AND '2026-12-05 22:12')
  AND EXISTS (SELECT 1 FROM fechaduras f
              JOIN cabines vizinha ON vizinha.numero = f.cabine
              JOIN cabines c ON c.porta_interna = vizinha.porta_interna AND c.numero <> vizinha.numero
              WHERE f.pessoa_id = a.id AND f.cabine <> a.cabine AND c.numero = 7);
```

## As tabelas (schema `trem`)

| Tabela | Colunas | O que guarda |
|---|---|---|
| `pessoas` | `id`, `nome`, `papel` | todo mundo dos registros do trem: anfitrião (o Augusto), convidado, passageiro ou tripulação |
| `paradas` | `estacao`, `chegada`, `partida` | as cinco estações; `chegada` vazia na primeira, `partida` vazia na última |
| `cabines` | `numero`, `vagao`, `porta_interna` | as 24 cabines (1 a 12 no vagão 2, 13 a 24 no vagão 3) e o código da porta interna que cada uma divide com a vizinha |
| `bilhetes` | `id`, `pessoa_id`, `origem`, `destino`, `cabine` | as passagens; `cabine` vazia (`NULL`) na poltrona, no vagão 4 |
| `consumos` | `id`, `pessoa_id`, `item`, `valor`, `data_hora` | o que foi pago no vagão-restaurante, aberto das 19h à 1h e das 6h às 6h55; `pessoa_id` vazio quando foi pago em dinheiro |
| `pedidos` | `id`, `cabine`, `item`, `pedido_em`, `entregue_em`, `entregue_por` | o serviço de cabine: o comissário do vagão leva o pedido até a porta |
| `fechaduras` | `id`, `cabine`, `pessoa_id`, `data_hora` | cada vez que um cartão abriu uma cabine por fora; os comissários e o chefe do trem têm cartão-mestre |

O jogador lê só essas tabelas (`GRANT USAGE` no schema e `SELECT` nas tabelas). O jogo põe `trem` no `search_path` quando o caso 4 está aberto, então o jogador escreve `FROM bilhetes`, sem o nome do schema.

## Os dados

Os dados são gerados por `ferramentas/GeradorDoCasoDoTrem.java`, com semente fixa: rodar de novo gera exatamente o mesmo arquivo `V12__caso_4_dados_do_trem.sql`. Tudo o que o anfitrião e os convidados fazem é escrito à mão no gerador; o resto (os outros passageiros, as compras deles, as portas que eles abrem e a arrumação das camas) é distração sorteada, que segue estas regras, conferidas pelo próprio gerador antes de escrever o arquivo:

1. Cada consumo é pago com o restaurante aberto e, quando tem nome, por alguém a bordo. Doze foram pagos em dinheiro, sem nome, e um deles fica entre a entrega do chocolate e a morte: é ele que faz o `NOT IN` não achar ninguém.
2. Cada passageiro só abre a cabine do próprio cartão, e só enquanto está a bordo. Só quatro passageiros abrem uma cabine diferente da do bilhete: a Celeste, o Rodrigo e o par do vagão 3.
3. A cabine 7 só foi aberta pelo Augusto e pelo Tobias, e a 8, só pela Celeste e pelo Tobias. Nada do Augusto depois das 22h12.
4. Os cartões-mestre: o Tobias só abre o vagão 2, a Rosana Paixão só o vagão 3, e o chefe do trem só a cabine 19, à 1h12, para o passageiro que perdeu o cartão.
5. Cada pedido é de uma cabine com alguém a bordo, e a entrega abre a porta 15 segundos antes, com o cartão do comissário.

O teste `ResolucaoDoCasoDoTremTests` roda as consultas de referência, as armadilhas e essas regras como o jogador (com o usuário somente leitura e o schema `trem`) a cada build. O `PartidaCompletaTests` joga o caso 4 inteiro pela API, depois de resolver os casos 1 a 3.
