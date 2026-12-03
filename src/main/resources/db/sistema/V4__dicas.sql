-- As dicas de cada fase, da mais fraca (1) até a resposta (4). A tela mostra
-- uma de cada vez, na lâmpada do canto da tela, e só na fase em que o jogador
-- está. A dica 4 traz a resposta em texto, de propósito: ela só sai pela API
-- para quem já abriu as dicas 1 a 3 daquela fase.
--
-- No texto, o que está entre crases aparece na tela como código. A coluna
-- consulta é um SQL que o jogador pode colocar no terminal com um toque.
CREATE TABLE dicas (
    fase      INTEGER  NOT NULL REFERENCES fases (numero),
    numero    SMALLINT NOT NULL CHECK (numero BETWEEN 1 AND 4),
    texto     TEXT     NOT NULL,
    consulta  TEXT,
    PRIMARY KEY (fase, numero)
);

-- Quais dicas cada jogador abriu, e quando. O ranking da etapa 7 pode usar.
CREATE TABLE dicas_abertas (
    jogador_id  BIGINT      NOT NULL REFERENCES jogadores (id),
    fase        INTEGER     NOT NULL,
    numero      SMALLINT    NOT NULL,
    aberta_em   TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (jogador_id, fase, numero),
    FOREIGN KEY (fase, numero) REFERENCES dicas (fase, numero)
);

INSERT INTO dicas (fase, numero, texto, consulta) VALUES

-- Fase 1: A porta que lembra de tudo (WHERE)
(1, 1,
$$Tudo começa na tabela `acessos`. Cada linha é um crachá encostando numa porta: tem o local, a data e a hora, e se a porta abriu. Olhe as primeiras linhas para conhecer os dados.$$,
$$SELECT *
FROM acessos
LIMIT 20;$$),

(1, 2,
$$Você só quer as entradas na Sala do Troféu, e o nome do local tem acento. Veja como cada local está escrito e use exatamente o mesmo texto no `WHERE`, entre aspas simples.$$,
$$SELECT DISTINCT local
FROM acessos;$$),

(1, 3,
$$Junte os filtros com `AND`: o local e o horário, entre 22h e 23h da sexta, 13/11. Esta consulta ainda traz quem foi barrado, porque a fechadura registra também as tentativas. Falta ficar só com quem entrou de verdade: `resultado = 'liberado'`.$$,
$$SELECT DISTINCT cracha, resultado
FROM acessos
WHERE local = 'Sala do Troféu'
  AND data_hora BETWEEN '2026-11-13 22:00' AND '2026-11-13 23:00'
ORDER BY cracha;$$),

(1, 4,
$$Resposta: BZ-0001, BZ-0256, BZ-0315, BZ-0777. São os quatro crachás que abriram a porta da Sala do Troféu entre 22h e 23h. Rode a consulta e toque nos crachás para anotar.$$,
$$SELECT DISTINCT cracha
FROM acessos
WHERE local = 'Sala do Troféu'
  AND resultado = 'liberado'
  AND data_hora BETWEEN '2026-11-13 22:00' AND '2026-11-13 23:00'
ORDER BY cracha;$$),

-- Fase 2: Cada um com sua versão (JOIN)
(2, 1,
$$A tabela `acessos` só conhece o código do crachá, e crachá não é pessoa. O nome do dono está na tabela `pessoas`, e o que cada um contou à segurança está em `depoimentos`. Você vai precisar juntar as tabelas com `JOIN`.$$,
$$SELECT *
FROM pessoas
LIMIT 10;$$),

(2, 2,
$$Ligue `acessos` e `pessoas` pela coluna que as duas têm em comum: `acessos.cracha = pessoas.cracha`. Esta consulta mostra de quem são os crachás que entraram na sala entre 22h e 23h, em ordem de horário.$$,
$$SELECT a.data_hora, a.cracha, p.nome
FROM acessos a
JOIN pessoas p ON p.cracha = a.cracha
WHERE a.local = 'Sala do Troféu'
  AND a.resultado = 'liberado'
  AND a.data_hora BETWEEN '2026-11-13 22:00' AND '2026-11-13 23:00'
ORDER BY a.data_hora;$$),

(2, 3,
$$Junte também os depoimentos, com `depoimentos.pessoa_id = pessoas.id`, e leia em ordem de horário. A Zuleide viu o pato no lugar às 22h35. Qual crachá entrou depois dela? O dono desse crachá estava mesmo lá?$$,
$$SELECT a.data_hora AS entrada, p.nome, p.funcao, d.texto
FROM acessos a
JOIN pessoas p     ON p.cracha = a.cracha
JOIN depoimentos d ON d.pessoa_id = p.id
WHERE a.local = 'Sala do Troféu'
  AND a.resultado = 'liberado'
  AND a.data_hora BETWEEN '2026-11-13 22:00' AND '2026-11-13 23:00'
ORDER BY a.data_hora, d.data_hora;$$),

(2, 4,
$$Resposta: Otávio Prates. O crachá dele, o BZ-0256, entrou às 22h46, depois que a Zuleide viu o pato. Mas o Otávio passou a noite no karaokê, e duas pessoas confirmam. No depoimento, ele conta que perdeu o crachá na quarta.$$,
$$SELECT p.nome, a.cracha, a.data_hora
FROM acessos a
JOIN pessoas p ON p.cracha = a.cracha
WHERE a.local = 'Sala do Troféu'
  AND a.resultado = 'liberado'
  AND a.data_hora > '2026-11-13 22:35:48'
  AND a.data_hora <= '2026-11-13 23:00';$$),

-- Fase 3: A mochila verde-limão (datas e subconsultas)
(3, 1,
$$Ache o depoimento da testemunha procurando a palavra mochila no texto. O `ILIKE` com `%` procura um pedaço de texto em qualquer posição, sem ligar para maiúsculas.$$,
$$SELECT p.nome, d.data_hora, d.texto
FROM depoimentos d
JOIN pessoas p ON p.id = d.pessoa_id
WHERE d.texto ILIKE '%mochila%';$$),

(3, 2,
$$A testemunha fala da mochila verde-limão da promoção de Sexta-feira 13. Na tabela `compras`, veja quem comprou a `Mochila Bug Zero verde-limão` na sexta (13/11), antes das 22h50, a hora em que ela foi vista. Lembre que `data_hora` tem data e hora.$$,
$$SELECT p.nome, c.data_hora AS comprou_em
FROM compras c
JOIN pessoas p ON p.id = c.pessoa_id
WHERE c.produto = 'Mochila Bug Zero verde-limão'
  AND c.data_hora >= '2026-11-13'
  AND c.data_hora <  '2026-11-13 22:50'
ORDER BY c.data_hora;$$),

(3, 3,
$$Sobraram cinco compradores. O Otávio perdeu o crachá no almoço de quarta (11/11), entre 12h e 13h, no Refeitório. Esta consulta mostra os crachás que passaram lá nessa hora. Use ela dentro da outra, como subconsulta: `p.cracha IN (SELECT cracha FROM acessos WHERE ...)`.$$,
$$SELECT DISTINCT cracha
FROM acessos
WHERE local = 'Refeitório'
  AND data_hora BETWEEN '2026-11-11 12:00' AND '2026-11-11 13:00';$$),

(3, 4,
$$Resposta: Diego Fontes, Murilo Tavares, Renata Kobayashi. Os três compraram a mochila na sexta, antes das 22h50, e estavam no refeitório quando o crachá do Otávio sumiu.$$,
$$SELECT p.nome, c.data_hora AS comprou_em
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
ORDER BY p.nome;$$),

-- Fase 4: Quem rondava o pato (GROUP BY)
(4, 1,
$$Conte quantas vezes cada um dos três suspeitos entrou na Sala do Troféu. Para contar por grupo, use `GROUP BY` com `COUNT(*)`. Esta consulta mostra a ideia, contando as passagens por local.$$,
$$SELECT local, COUNT(*) AS passagens
FROM acessos
GROUP BY local
ORDER BY passagens DESC;$$),

(4, 2,
$$Cuidado com o que entra na conta: só as entradas de verdade (`resultado = 'liberado'`) e só a semana do evento, de segunda (09/11) a domingo (15/11): `data_hora >= '2026-11-09' AND data_hora < '2026-11-16'`.$$,
NULL),

(4, 3,
$$Esta contagem já tem os filtros certos, mas ainda inclui todo mundo: o primeiro da lista é o segurança, que faz rondas toda noite. Fique só com os três suspeitos: `p.nome IN ('Diego Fontes', 'Murilo Tavares', 'Renata Kobayashi')`.$$,
$$SELECT p.nome, COUNT(*) AS visitas
FROM acessos a
JOIN pessoas p ON p.cracha = a.cracha
WHERE a.local = 'Sala do Troféu'
  AND a.resultado = 'liberado'
  AND a.data_hora >= '2026-11-09'
  AND a.data_hora <  '2026-11-16'
GROUP BY p.nome
ORDER BY visitas DESC;$$),

(4, 4,
$$Resposta: Murilo Tavares. Ele entrou 6 vezes na Sala do Troféu na semana do evento. O Diego entrou 2 vezes, e a Renata, 1.$$,
$$SELECT p.nome, COUNT(*) AS visitas
FROM acessos a
JOIN pessoas p ON p.cracha = a.cracha
WHERE a.local = 'Sala do Troféu'
  AND a.resultado = 'liberado'
  AND a.data_hora >= '2026-11-09'
  AND a.data_hora <  '2026-11-16'
  AND p.nome IN ('Diego Fontes', 'Murilo Tavares', 'Renata Kobayashi')
GROUP BY p.nome
ORDER BY visitas DESC;$$);
