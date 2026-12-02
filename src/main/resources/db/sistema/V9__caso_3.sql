-- Caso 3, "O Fantasma do Museu", no Museu Monteverde: o caso, as 4 fases (9 a 12)
-- e as dicas. As tabelas ficam no schema museu do banco do caso (migrações V9 e
-- V10 de db/caso). A história e as fases estão em docs/planejamento/06-caso-3-o-fantasma-do-museu.md.
-- resposta_hash é o SHA-256 da forma canônica da resposta certa (veja FormaCanonica).

INSERT INTO casos (numero, titulo, lugar, esquema, tabelas, historia, epilogo) VALUES
(3, 'O Fantasma do Museu', 'Museu Monteverde', 'museu',
ARRAY['amostras', 'lanternas', 'pessoas', 'sensores', 'rondas', 'vendas', 'copistas'],
$$Sábado, 28 de novembro de 2026. O Museu Monteverde, num casarão de 1880, fecha as portas às 22h, depois da Noite das Lendas: uma visita no escuro, à luz de lanternas, que conta a história da Condessa Leonor. Dizem que o fantasma dela anda pelos corredores de madrugada, procurando o próprio retrato: A Dama de Azul, pintado em 1887, a joia do museu.

Às 2h13, o vigia, seu Ademar, viu uma figura branca flutuando no corredor, com uma luz na mão. Ele correu para a guarita, trancou a porta e só saiu quando o dia clareou. De manhã, tudo parecia no lugar. Até que a perita do seguro olhou A Dama de Azul de perto: o quadro na parede é uma cópia. O original sumiu.

Fantasma não troca quadro. Mas o museu guarda tudo: as análises das tintas, as lanternas da Noite das Lendas, os sensores das salas e a ronda do vigia. Você tem acesso ao banco de dados. Descubra quem é o fantasma.$$,
$$Caso encerrado! O fantasma é Lúcio Vilela, copista.

Fazia três meses que o Lúcio copiava A Dama de Azul, todo dia, na frente do quadro. Ele apostou com a turma do curso de pintura que a cópia dele era tão perfeita que ninguém ia notar a troca. Até a tela ele comprou do tamanho exato do original. No sábado, depois da Noite das Lendas, ficou com a lanterna e se escondeu no Ateliê, debaixo de um lençol branco, no meio das telas cobertas. O vigia passou por ele três vezes e não viu nada.

À 1h41, ele levou a cópia até a Sala Azul e trocou os quadros. Às 2h13, saindo com o original embrulhado no lençol e a lanterna na mão, deu de cara com o seu Ademar no corredor. Virou fantasma sem querer. Às 7h, saiu pela porta dos fundos, junto com a equipe da limpeza.

Só errou num detalhe: o azul. A Condessa foi pintada em 1887 com azul-da-prússia. O Lúcio usou azul ftalocianina, que só foi inventado em 1935.

A Dama de Azul original estava no Ateliê, atrás do cavalete dele, ainda embrulhada no lençol do fantasma, e voltou para a parede no mesmo dia. A cópia agora fica na entrada do museu, com uma plaquinha: "A cópia que quase enganou todo mundo". E o seu Ademar? Continua jurando que viu a Condessa.$$);

INSERT INTO fases (numero, caso, ordem, titulo, conceito, pista, tabelas, tipo_resposta, resposta_lista, resposta_hash) VALUES
(9, 3, 1, 'O azul que não existia', 'EXCEPT',
'A perita tem certeza: o quadro na parede é uma cópia. Em março de 2019, numa restauração, um laboratório analisou as tintas da Dama de Azul, parte por parte. Hoje cedo, a perita analisou de novo o quadro da parede. Cada análise virou uma linha da tabela amostras. Qual pigmento aparece no quadro de hoje e não aparecia na Dama de Azul de 2019?

Responda com o nome do pigmento, como está na tabela.

Dica: hoje a perita analisou outros quadros também.',
ARRAY['amostras'], 'texto', false,
'b24ebd5f5b1de23958da95e2c13c343fa45048c7d2638a440f32cebc9553032a'),

(10, 3, 2, 'Uma luz no escuro', 'IS NULL',
'O seu Ademar viu o fantasma com uma luz na mão. Na Noite das Lendas, o museu fica no escuro, e cada visitante pega uma lanterna na entrada e devolve na saída. Na tabela lanternas, quando a lanterna não volta, a devolução fica vazia: NULL. Quem não devolveu a lanterna no sábado, 28/11?

Responda com os nomes completos, separados por vírgula.

Dica: o vazio não se compara com o sinal de igual.',
ARRAY['amostras', 'lanternas', 'pessoas'], 'nome', true,
'7cd76971d1e341a171b9ea45ad0790659b050bb27e1d49c90b33e88243829ad6'),

(11, 3, 3, 'Os passos do fantasma', 'LEFT JOIN',
'Os sensores das salas registram cada movimento durante a noite. O seu Ademar faz uma ronda por hora, e a tabela rondas diz em que sala ele estava, de que horas até que horas. Um movimento numa sala enquanto o vigia está nela é do vigia. O resto é do fantasma. Só que o sensor não percebe quem fica parado, e o fantasma ficou escondido, sem se mexer, até a hora de agir. Na madrugada de domingo, em que sala o fantasma se mexeu pela primeira vez?

Responda com o nome da sala, como está na tabela.

Dica: às 2h13, o seu Ademar correu do Corredor para a guarita, que fica ao lado do Hall.',
ARRAY['amostras', 'lanternas', 'pessoas', 'sensores', 'rondas'], 'texto', false,
'e78a7435f2b326109c617df594cca2c08981ab90ab6947f381553d450c2968ad'),

(12, 3, 4, 'Três pistas, um fantasma', 'INTERSECT',
'O fantasma se escondeu no Ateliê, onde os copistas guardam as telas: a cópia esperou ali, no meio das outras, até a noite da troca. Agora junte as três pistas. O fantasma não devolveu a lanterna no sábado. Pintou a cópia com azul ftalocianina, que na cidade só a Casa das Tintas vende (tabela vendas). E está no cadastro de copistas da Dama de Azul (tabela copistas). Quem está nas três listas?

Responda com o nome completo do fantasma.',
ARRAY['amostras', 'lanternas', 'pessoas', 'sensores', 'rondas', 'vendas', 'copistas'], 'nome', false,
'ea816e22b6fc8aa3fdfd9762dcc0240938441754d7cb1913557956d1574dad2a');

INSERT INTO dicas (fase, numero, texto, consulta) VALUES

-- Fase 9: O azul que não existia (EXCEPT)
(9, 1,
$$Cada linha de `amostras` é um pedacinho de tinta tirado de um quadro: a `obra`, a `data` da análise, a `parte` do quadro e o `pigmento` encontrado. Veja quais quadros foram analisados, e quando.$$,
$$SELECT DISTINCT obra, data
FROM amostras
ORDER BY data, obra;$$),

(9, 2,
$$O `EXCEPT` tira do primeiro resultado tudo o que também aparece no segundo. Aqui, os pigmentos das análises de hoje, menos os de 2019. A ordem importa: fica o que vem antes do `EXCEPT`.$$,
$$SELECT pigmento FROM amostras
WHERE data = '2026-11-29'
EXCEPT
SELECT pigmento FROM amostras
WHERE data < '2026-01-01';$$),

(9, 3,
$$Sobrou pigmento demais: hoje a perita analisou três quadros, e só um deles é a Dama. Coloque `obra = 'A Dama de Azul'` nas duas consultas, a de cima e a de baixo do `EXCEPT`.$$,
NULL),

(9, 4,
$$Resposta: azul ftalocianina. Em 2019, o vestido e a fita da Dama eram de azul-da-prússia. No quadro de hoje, são de azul ftalocianina, um pigmento inventado em 1935, quase 50 anos depois do quadro: só pode ser cópia.$$,
$$SELECT pigmento FROM amostras
WHERE obra = 'A Dama de Azul' AND data = '2026-11-29'
EXCEPT
SELECT pigmento FROM amostras
WHERE obra = 'A Dama de Azul' AND data < '2026-01-01';$$),

-- Fase 10: Uma luz no escuro (IS NULL)
(10, 1,
$$Cada linha de `lanternas` é um empréstimo: o número da `lanterna`, quem pegou (`pessoa_id`), a `retirada` e a `devolucao`. Olhe os empréstimos mais recentes.$$,
$$SELECT *
FROM lanternas
ORDER BY retirada DESC
LIMIT 20;$$),

(10, 2,
$$Vazio, no SQL, é `NULL`, e o `= NULL` nunca dá certo: NULL quer dizer que não se sabe o valor, e nada é igual a um valor que não se sabe. Para achar o vazio, use `IS NULL`.$$,
$$SELECT *
FROM lanternas
WHERE devolucao IS NULL;$$),

(10, 3,
$$A Noite das Lendas acontece todo sábado de novembro, e outras lanternas já tinham sumido antes. Fique só com as retiradas do dia 28 e junte com `pessoas` para ver os nomes.$$,
NULL),

(10, 4,
$$Resposta: Iolanda Sarmento, Lúcio Vilela, Norma Valim. As outras três lanternas que não voltaram são de sábados anteriores.$$,
$$SELECT p.nome, l.lanterna, l.retirada
FROM lanternas l
JOIN pessoas p ON p.id = l.pessoa_id
WHERE l.devolucao IS NULL
  AND l.retirada >= '2026-11-28';$$),

-- Fase 11: Os passos do fantasma (LEFT JOIN)
(11, 1,
$$Na tabela `sensores`, cada linha é um movimento: a `sala` e a `data_hora`. Na tabela `rondas`, cada linha é uma sala que o vigia conferiu, do `inicio` ao `fim`. Veja os movimentos da madrugada de domingo, em ordem.$$,
$$SELECT sala, data_hora
FROM sensores
WHERE data_hora >= '2026-11-29'
ORDER BY data_hora;$$),

(11, 2,
$$O `LEFT JOIN` mantém todas as linhas da primeira tabela, mesmo as que não têm par na outra: quando não há par, as colunas da outra tabela vêm `NULL`. Junte cada movimento com a ronda da mesma sala, no mesmo horário.$$,
$$SELECT s.sala, s.data_hora, r.inicio, r.fim
FROM sensores s
LEFT JOIN rondas r ON r.sala = s.sala
                  AND s.data_hora BETWEEN r.inicio AND r.fim
WHERE s.data_hora >= '2026-11-29'
ORDER BY s.data_hora;$$),

(11, 3,
$$Os movimentos que importam são os que ficaram sem ronda: coloque `AND r.id IS NULL` no `WHERE`. O primeiro deles, na ordem do horário, mostra onde o fantasma estava escondido. Os movimentos na Escadaria e no Hall às 2h13 são do seu Ademar, correndo para a guarita.$$,
NULL),

(11, 4,
$$Resposta: Ateliê. À 1h41, o fantasma se mexeu pela primeira vez no Ateliê, passou pelo Corredor e ficou quase meia hora na Sala Azul. Depois do susto das 2h13, escondeu o original no Ateliê, voltou para acertar a moldura e se escondeu de novo no Ateliê, onde não se mexeu mais.$$,
$$SELECT s.sala, s.data_hora
FROM sensores s
LEFT JOIN rondas r ON r.sala = s.sala
                  AND s.data_hora BETWEEN r.inicio AND r.fim
WHERE r.id IS NULL
  AND s.data_hora >= '2026-11-29'
ORDER BY s.data_hora;$$),

-- Fase 12: Três pistas, um fantasma (INTERSECT)
(12, 1,
$$A tabela `vendas` tem as vendas de novembro da Casa das Tintas: quem comprou (`pessoa_id`), o `produto`, a quantidade e quando. A tabela `copistas` diz quem pode copiar cada obra, de que dia até que dia. Veja quem comprou o azul da cópia.$$,
$$SELECT p.nome, v.produto, v.data_hora
FROM vendas v
JOIN pessoas p ON p.id = v.pessoa_id
WHERE v.produto LIKE '%ftalocianina%';$$),

(12, 2,
$$O `UNION` junta duas listas; o `INTERSECT` fica só com o que aparece nas duas. Comece com duas listas: quem não devolveu a lanterna no sábado e quem comprou azul ftalocianina.$$,
$$SELECT p.nome FROM lanternas l JOIN pessoas p ON p.id = l.pessoa_id
WHERE l.devolucao IS NULL AND l.retirada >= '2026-11-28'
INTERSECT
SELECT p.nome FROM vendas v JOIN pessoas p ON p.id = v.pessoa_id
WHERE v.produto LIKE '%ftalocianina%';$$),

(12, 3,
$$Sobraram duas pessoas. Coloque mais um `INTERSECT` no fim, com quem está no cadastro de copistas da Dama de Azul: `SELECT p.nome FROM copistas c JOIN pessoas p ON p.id = c.pessoa_id WHERE c.obra = 'A Dama de Azul'`.$$,
NULL),

(12, 4,
$$Resposta: Lúcio Vilela, o único nas três listas. A Norma comprou o azul e não devolveu a lanterna, mas não é copista. A Iolanda copia a Dama, mas pinta com azul-da-prússia. E o Gaspar copia a Dama e comprou o mesmo azul, mas devolveu a lanterna às 21h52.$$,
$$SELECT p.nome FROM lanternas l JOIN pessoas p ON p.id = l.pessoa_id
WHERE l.devolucao IS NULL AND l.retirada >= '2026-11-28'
INTERSECT
SELECT p.nome FROM vendas v JOIN pessoas p ON p.id = v.pessoa_id
WHERE v.produto LIKE '%ftalocianina%'
INTERSECT
SELECT p.nome FROM copistas c JOIN pessoas p ON p.id = c.pessoa_id
WHERE c.obra = 'A Dama de Azul';$$);
