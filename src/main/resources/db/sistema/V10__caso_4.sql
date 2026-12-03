-- Caso 4, "Morte no Expresso Aurora", no trem noturno Expresso Aurora: o caso, as
-- 4 fases (13 a 16) e as dicas. As tabelas ficam no schema trem do banco do caso
-- (migrações V11 e V12 de db/caso). A história e as fases estão em
-- docs/planejamento/07-caso-4-morte-no-expresso-aurora.md.
-- resposta_hash é o SHA-256 da forma canônica da resposta certa (veja FormaCanonica).

INSERT INTO casos (numero, titulo, lugar, esquema, tabelas, historia, epilogo) VALUES
(4, 'Morte no Expresso Aurora', 'Expresso Aurora', 'trem',
ARRAY['pessoas', 'bilhetes', 'paradas', 'consumos', 'pedidos', 'fechaduras', 'cabines'],
$$Sábado, 5 de dezembro de 2026. O Expresso Aurora, o trem noturno mais elegante do país, sai de Vila Serena às 19h e chega a Porto Dourado às 7h da manhã. A bordo, Augusto Pimenta, o Rei do Chocolate, comemora os 40 anos do Bombom Aurora, o doce mais famoso da Chocolates Pimenta, com os convidados que ele chamou para a viagem.

Às 6h30 de domingo, o comissário Tobias bateu na cabine 7 para acordar o Augusto. Ninguém respondeu. Ele abriu a porta com o cartão-mestre e encontrou o Rei do Chocolate caído no chão, sem vida. Otávio Rangel, um médico que viajava no trem, não teve dúvida: veneno, misturado no chocolate quente que o Augusto pediu à noite. O relógio dele quebrou na queda e parou às 22h12.

O mistério: a porta da cabine 7 abre com cartão, e a fechadura anota cada entrada. Ninguém além do Augusto e do comissário entrou ali. Mas o trem guarda tudo: os bilhetes, as paradas, o consumo no vagão-restaurante, os pedidos das cabines e o registro das fechaduras. Você tem acesso ao banco de dados. Descubra quem matou o Rei do Chocolate.$$,
$$Caso encerrado! Quem matou o Rei do Chocolate foi Celeste Andrade, a confeiteira que criou o Bombom Aurora.

Em 1986, a Celeste trabalhava na Chocolates Pimenta e inventou o bombom numa viagem no próprio Expresso Aurora. O Augusto registrou a receita no nome dele, ficou famoso e nunca mais falou dela. Quarenta anos depois, ele a convidou para a festa como "a primeira funcionária da empresa". Ela aceitou, e levou um plano na bagagem.

No embarque, pediu ao Rodrigo para trocar de cabine: disse que a 8 ficava mais perto do vagão-restaurante, e que andar no trem balançando era difícil na idade dela. O Rodrigo, gentil, aceitou, e o seu Valdomiro reprogramou os cartões. Assim, a Celeste ficou na cabine 8, a que divide a porta interna com a cabine 7. E o Augusto nunca passava o trinco do lado dele: achava que o sobrinho estava do outro lado.

Às 21h28, ela entrou na cabine 8 e esperou. Logo depois das 22h, quando ouviu o chuveiro da cabine 7, abriu o trinco, passou pela porta interna e pôs o veneno no chocolate. Às 22h12, no escuro do Túnel da Serra, o Augusto tomou o resto da xícara. Às 22h35, a Celeste já estava no vagão-restaurante, tomando um chá de hortelã na frente de todo mundo.

Só que a fechadura da cabine 8 anotou o cartão dela às 21h28, e ninguém mais entrou ali antes da morte.

Hoje, a caixa do Bombom Aurora conta a história verdadeira: "Criado por Celeste Andrade, em 1986". E o Rodrigo nunca mais aceitou trocar de lugar com ninguém, nem no cinema.$$);

INSERT INTO fases (numero, caso, ordem, titulo, conceito, pista, tabelas, tipo_resposta, resposta_lista, resposta_hash) VALUES
(13, 4, 1, 'A bordo do Expresso', 'Mesma tabela, dois JOINs',
'O relógio do Augusto parou às 22h12: essa é a hora da morte. O Expresso Aurora para em cinco estações, e a tabela paradas diz quando o trem chega e quando sai de cada uma. Cada bilhete diz onde a pessoa embarcou (origem) e onde desembarcou (destino). Dos convidados do Augusto, quem estava a bordo às 22h12?

Responda com os nomes completos, separados por vírgula.

Dica: a tabela paradas entra duas vezes na consulta, uma para a origem e outra para o destino.',
ARRAY['pessoas', 'bilhetes', 'paradas'], 'nome', true,
'808a73d01b7dfdceaf4528c4c4baa16ad9813019b02a9e6ccd8a3725d51aaaaf'),

(14, 4, 2, 'Quem não tem álibi', 'NOT EXISTS',
'O comissário Tobias levou um chocolate quente à cabine 7 e viu o Augusto tomar o primeiro gole: estava ótimo. Então o veneno foi posto na xícara depois da entrega e antes da morte, às 22h12. A hora da entrega está na tabela pedidos. Quem pagou alguma coisa no vagão-restaurante nesse intervalo tem álibi: a garçonete lembra de cada um, sentado lá. Dos convidados que estavam a bordo, quem não tem álibi?

Responda com os nomes completos, separados por vírgula.

Dica: na tabela consumos, quem pagou em dinheiro fica sem nome.',
ARRAY['pessoas', 'bilhetes', 'paradas', 'consumos', 'pedidos'], 'nome', true,
'03a6cad474d9448c0bdc0de152d6da22bb4f9ebd134e2d3ba861fecf703d3154'),

(15, 4, 3, 'Os cartões trocados', 'EXISTS',
'A fechadura de cada cabine anota todo cartão que abre a porta por fora. No embarque, cada passageiro recebe o cartão da cabine do bilhete. Mas o chefe do trem, seu Valdomiro, lembra que reprogramou alguns cartões, a pedido de passageiros que queriam trocar de cabine. Ele só não lembra de quem. Quais convidados do Augusto abriram uma cabine diferente da que está no bilhete?

Responda com os nomes completos, separados por vírgula.',
ARRAY['pessoas', 'bilhetes', 'paradas', 'consumos', 'pedidos', 'fechaduras'], 'nome', true,
'5053d70da4b109d2bc94b9b17dd82ca25b114458bfe15d93dacb6c28643ca094'),

(16, 4, 4, 'A porta entre as cabines', 'Self join',
'Só o Augusto e o Tobias abriram a porta da cabine 7. Mas, no Expresso Aurora, as cabines vêm em pares: duas cabines vizinhas dividem uma porta interna, sem fechadura de cartão, só com um trinco de cada lado. Na tabela cabines, as duas cabines de um par têm o mesmo código em porta_interna. Qual cabine divide a porta interna com a cabine 7? E quem foi a última pessoa a entrar nela antes da morte, às 22h12?

Responda com o nome completo dessa pessoa.',
ARRAY['pessoas', 'bilhetes', 'paradas', 'consumos', 'pedidos', 'fechaduras', 'cabines'], 'nome', false,
'cc7f972a46144b4d7eed6781bc72ef65127daac44d1d7278f4484b4db78ab8c3');

INSERT INTO dicas (fase, numero, texto, consulta) VALUES

-- Fase 13: A bordo do Expresso (mesma tabela, dois JOINs)
(13, 1,
$$Comece pelas estações. A tabela `paradas` tem a `chegada` e a `partida` do trem em cada uma. Na primeira estação não há chegada, e na última não há partida: essas colunas ficam vazias (`NULL`).$$,
$$SELECT *
FROM paradas
ORDER BY partida;$$),

(13, 2,
$$Um bilhete tem duas estações: a `origem` e o `destino`. Para saber a hora das duas, junte `paradas` duas vezes, cada uma com um apelido: `embarque` para a origem e `desembarque` para o destino.$$,
$$SELECT p.nome, b.origem, embarque.partida, b.destino, desembarque.chegada
FROM bilhetes b
JOIN pessoas p ON p.id = b.pessoa_id
JOIN paradas embarque ON embarque.estacao = b.origem
JOIN paradas desembarque ON desembarque.estacao = b.destino
WHERE p.papel = 'convidado';$$),

(13, 3,
$$Estava a bordo às 22h12 quem embarcou antes e desembarcou depois: a `partida` da estação de embarque é até `'2026-12-05 22:12'`, e a `chegada` à estação de desembarque é depois disso. Coloque as duas condições no `WHERE`.$$,
NULL),

(13, 4,
$$Resposta: Bruno Kessler, Celeste Andrade, Lívia Prado, Rodrigo Pimenta, Vera Matos. O Fausto desceu em Campo Alegre às 20h40, e a Helena só embarcou em Serra Azul, às 23h40.$$,
$$SELECT p.nome
FROM bilhetes b
JOIN pessoas p ON p.id = b.pessoa_id
JOIN paradas embarque ON embarque.estacao = b.origem
JOIN paradas desembarque ON desembarque.estacao = b.destino
WHERE p.papel = 'convidado'
  AND embarque.partida <= '2026-12-05 22:12'
  AND desembarque.chegada >= '2026-12-05 22:12'
ORDER BY p.nome;$$),

-- Fase 14: Quem não tem álibi (NOT EXISTS)
(14, 1,
$$Veja o chocolate na tabela `pedidos`: `pedido_em` é a hora em que o Augusto pediu, e `entregue_em`, a hora em que o Tobias entregou. O veneno entrou depois da entrega.$$,
$$SELECT *
FROM pedidos
WHERE cabine = 7;$$),

(14, 2,
$$O `NOT EXISTS` fica com as linhas para as quais a consulta de dentro não acha nada. A consulta de dentro usa a pessoa da consulta de fora (`c.pessoa_id = p.id`): para cada convidado, ela procura um consumo no intervalo.$$,
$$SELECT p.nome
FROM pessoas p
WHERE p.papel = 'convidado'
  AND NOT EXISTS (
      SELECT 1 FROM consumos c
      WHERE c.pessoa_id = p.id
        AND c.data_hora BETWEEN '2026-12-05 21:51:40' AND '2026-12-05 22:12'
  );$$),

(14, 3,
$$Apareceram o Fausto e a Helena, que nem estavam no trem às 22h12. Fique só com os cinco convidados a bordo, da fase anterior: `p.nome IN (...)`. E cuidado com o `NOT IN`: a lista dos consumos tem `NULL` (quem pagou em dinheiro), e um `NULL` na lista faz o `NOT IN` não achar ninguém.$$,
NULL),

(14, 4,
$$Resposta: Celeste Andrade, Lívia Prado, Rodrigo Pimenta. O Bruno pagou um whisky às 21h55 e outro às 22h06, e a Vera, um café às 21h58. A Lívia pagou uma água às 21h48, antes da entrega do chocolate: não serve de álibi.$$,
$$SELECT p.nome
FROM pessoas p
WHERE p.nome IN ('Bruno Kessler', 'Celeste Andrade', 'Lívia Prado',
                 'Rodrigo Pimenta', 'Vera Matos')
  AND NOT EXISTS (
      SELECT 1 FROM consumos c
      WHERE c.pessoa_id = p.id
        AND c.data_hora BETWEEN '2026-12-05 21:51:40' AND '2026-12-05 22:12'
  )
ORDER BY p.nome;$$),

-- Fase 15: Os cartões trocados (EXISTS)
(15, 1,
$$Cada linha de `fechaduras` é um cartão abrindo uma porta: a `cabine`, o dono do cartão (`pessoa_id`) e a hora. Veja as portas que os convidados abriram, ao lado da cabine do bilhete.$$,
$$SELECT p.nome, b.cabine AS cabine_do_bilhete, f.cabine AS cabine_aberta, f.data_hora
FROM fechaduras f
JOIN pessoas p ON p.id = f.pessoa_id
JOIN bilhetes b ON b.pessoa_id = p.id
WHERE p.papel = 'convidado'
ORDER BY p.nome, f.data_hora;$$),

(15, 2,
$$O `EXISTS` é o contrário do `NOT EXISTS`: fica com as linhas para as quais a consulta de dentro acha alguma coisa. E cada pessoa aparece uma vez só, mesmo que tenha aberto a porta várias vezes.$$,
$$SELECT p.nome
FROM pessoas p
WHERE p.papel = 'convidado'
  AND EXISTS (
      SELECT 1 FROM fechaduras f
      WHERE f.pessoa_id = p.id
  );$$),

(15, 3,
$$Agora junte o bilhete na consulta de fora (`JOIN bilhetes b ON b.pessoa_id = p.id`) e, na de dentro, procure uma porta aberta que não é a do bilhete: `f.cabine <> b.cabine`.$$,
NULL),

(15, 4,
$$Resposta: Celeste Andrade, Rodrigo Pimenta. Eles trocaram de cabine no embarque: a Celeste tem o bilhete da 11, mas o cartão dela abre a 8. O Rodrigo tem o bilhete da 8, mas dormiu na 11.$$,
$$SELECT p.nome
FROM pessoas p
JOIN bilhetes b ON b.pessoa_id = p.id
WHERE p.papel = 'convidado'
  AND EXISTS (
      SELECT 1 FROM fechaduras f
      WHERE f.pessoa_id = p.id
        AND f.cabine <> b.cabine
  );$$),

-- Fase 16: A porta entre as cabines (self join)
(16, 1,
$$Veja a tabela `cabines`: o número, o vagão e o código da porta interna. Duas cabines com o mesmo `porta_interna` são vizinhas e dividem a porta.$$,
$$SELECT *
FROM cabines
ORDER BY numero;$$),

(16, 2,
$$No self join, a tabela se junta com ela mesma, com dois apelidos. Aqui, `c` é a cabine 7, e `vizinha` é a outra cabine com a mesma porta interna. O `<>` tira a própria cabine 7 do resultado.$$,
$$SELECT c.numero, vizinha.numero AS vizinha
FROM cabines c
JOIN cabines vizinha ON vizinha.porta_interna = c.porta_interna
                    AND vizinha.numero <> c.numero
WHERE c.numero = 7;$$),

(16, 3,
$$A vizinha é a 8. Junte com `fechaduras` (`f.cabine = vizinha.numero`) e com `pessoas`, fique com as aberturas antes de `'2026-12-05 22:12'` e ordene da mais recente para a mais antiga. Cuidado: pelo bilhete, a 8 é do Rodrigo, mas o cartão que abre a porta pode ser de outra pessoa.$$,
NULL),

(16, 4,
$$Resposta: Celeste Andrade. Às 21h28, o cartão dela abriu a cabine 8, e ninguém mais entrou ali antes da morte. A porta interna, sem fechadura de cartão, era o caminho até o chocolate do Augusto.$$,
$$SELECT vizinha.numero, p.nome, f.data_hora
FROM cabines c
JOIN cabines vizinha ON vizinha.porta_interna = c.porta_interna
                    AND vizinha.numero <> c.numero
JOIN fechaduras f ON f.cabine = vizinha.numero
JOIN pessoas p ON p.id = f.pessoa_id
WHERE c.numero = 7
  AND f.data_hora < '2026-12-05 22:12'
ORDER BY f.data_hora DESC
LIMIT 1;$$);
