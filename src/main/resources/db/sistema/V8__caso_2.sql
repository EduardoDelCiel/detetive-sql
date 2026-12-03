-- Caso 2, "Cadê o Pipoca?", no Parque Girassol: o caso, as 4 fases (5 a 8) e as
-- dicas. As tabelas ficam no schema parque do banco do caso (migrações V7 e V8
-- de db/caso). A história e as fases estão em docs/planejamento/05-caso-2-cade-o-pipoca.md.
-- resposta_hash é o SHA-256 da forma canônica da resposta certa (veja FormaCanonica).

INSERT INTO casos (numero, titulo, lugar, esquema, tabelas, historia, epilogo) VALUES
(2, 'Cadê o Pipoca?', 'Parque Girassol', 'parque',
ARRAY['posts', 'pessoas', 'escala', 'catraca_norte', 'catraca_sul', 'votos', 'gatos'],
$$Domingo, 22 de novembro de 2026. O Parque Girassol está lotado para a Feira dos Bichanos: barracas, roda-gigante, o Urso Bolota dando tchau para as crianças e, às 18h, a final do concurso mais disputado da cidade, o Gato Mais Fofo do Ano.

O favorito é o Pipoca, um gato laranja de bigode torto e 40 mil seguidores. Às 15h, a dona dele, Ivone Bastos, deixou o Pipoca cochilando na caixa de transporte, na Tenda dos Gatos, e foi comprar pipoca. Quando voltou, às 15h20, a caixa estava aberta. E vazia.

Mas o parque guarda tudo: os posts da feira na rede social, a escala dos funcionários, as catracas dos dois portões e os votos do público no app. Você tem acesso ao banco de dados. Encontre o Pipoca antes da final.$$,
$$Caso encerrado! A culpada é Regina Albuquerque, dona da Duquesa.

A Duquesa, uma persa branca, sempre ficava em segundo lugar, atrás do Pipoca. No domingo, às 15h, a Regina viu a Tenda dos Gatos sem ninguém: a funcionária estava no intervalo. De chapéu e óculos escuros, ela colocou o Pipoca numa cesta de piquenique e pagou 50 reais para o Urso Bolota levar a "cesta surpresa" até o portão. O Juca, dentro da fantasia, nem desconfiou que tinha um gato lá dentro. Às 15h27, a Regina saiu pelo Portão Norte, deixou o Pipoca no carro e voltou pelo Portão Sul às 15h52, como se nada tivesse acontecido. E ainda votou na Duquesa de seis aparelhos diferentes.

O Pipoca foi encontrado no estacionamento, dormindo na cesta, em cima da mantinha da Duquesa e cercado de petiscos. A final atrasou meia hora. O Pipoca ganhou de novo, e a Duquesa ficou em segundo... de novo.$$);

INSERT INTO fases (numero, caso, ordem, titulo, conceito, pista, tabelas, tipo_resposta, resposta_lista, resposta_hash) VALUES
(5, 2, 1, 'A última foto', 'ILIKE, ORDER BY e LIMIT',
'Os fãs postam fotos do Pipoca com a hashtag #PipocaOGato, mas cada um escreve de um jeito. A Ivone deixou o Pipoca na Tenda dos Gatos às 15h e voltou às 15h20, no domingo, 22/11. Quem postou a última foto do Pipoca antes do sumiço?

Responda com o nome completo de quem postou.

Dica: pipoca também é comida, e a feira tem uma barraca de pipoca.',
ARRAY['posts'], 'nome', false,
'327b4f2b729c1917272d50e101934eafb77407b11832ffaa082ba6088d4fbec1'),

(6, 2, 2, 'O urso na foto', 'JOIN com horários',
'Na foto da Cíntia, às 15h12, o Urso Bolota, o mascote do parque, aparece do lado da caixa do Pipoca. Só que o urso passa o dia perto da roda-gigante, bem longe da Tenda dos Gatos. A tabela escala diz quem trabalhou em cada posto, de que horas até que horas. Quem estava dentro da fantasia na hora da foto?

Responda com o nome completo do funcionário.',
ARRAY['posts', 'pessoas', 'escala'], 'nome', false,
'a706c170f404c3c3e5fb15d732522bd589bf3af9445b4bfb8633ea1791c57dab'),

(7, 2, 3, 'A cesta de piquenique', 'UNION',
'O Juca confessou: às 15h14, uma pessoa de chapéu e óculos escuros pagou 50 reais para o Urso Bolota levar uma "cesta de piquenique surpresa" até a saída. Ele entregou a cesta no portão, e a pessoa saiu do parque entre 15h25 e 15h35. O Juca não lembra se foi no Portão Norte ou no Portão Sul, e cada portão tem a sua catraca, com a sua própria tabela. Quem saiu do parque nesse horário?

Responda com os nomes completos, separados por vírgula.',
ARRAY['posts', 'pessoas', 'escala', 'catraca_norte', 'catraca_sul'], 'nome', true,
'e219b9708b56c41d08ddd7f99fda2a58bd3785e34a5b85205fd48620a18041c6'),

(8, 2, 4, 'Um voto, muitos celulares', 'COUNT(DISTINCT) e HAVING',
'Quem tirou o Pipoca da final queria ver outro gato ganhar, e ainda tentou dar uma ajudinha no voto do público. A regra do app é clara: cada pessoa vota de um aparelho só. Entre as pessoas que saíram do parque na fase anterior, quem votou usando mais de um aparelho?

Responda com o nome completo do culpado.',
ARRAY['posts', 'pessoas', 'escala', 'catraca_norte', 'catraca_sul', 'votos', 'gatos'], 'nome', false,
'51e7d0e1f901699c3d226610718e4a5ddbdad6441ee406683f12fa0179832b0c');

INSERT INTO dicas (fase, numero, texto, consulta) VALUES

-- Fase 5: A última foto (ILIKE, ORDER BY e LIMIT)
(5, 1,
$$Os posts estão na tabela `posts`: quem postou (`autor`), quando (`data_hora`), o texto e as curtidas. Olhe as primeiras linhas para conhecer os dados.$$,
$$SELECT *
FROM posts
LIMIT 20;$$),

(5, 2,
$$O `LIKE` liga para maiúsculas: `'%#PipocaOGato%'` não acha quem escreveu `#pipocaogato`. O `ILIKE` não liga. E procure a hashtag inteira: só `pipoca` traz também a pipoca de comer.$$,
$$SELECT autor, data_hora, texto
FROM posts
WHERE texto ILIKE '%#pipocaogato%'
ORDER BY data_hora;$$),

(5, 3,
$$Agora fique só com os posts de antes do sumiço, no domingo, antes das 15h20. Com `ORDER BY data_hora DESC`, o mais recente vem primeiro. Falta colocar `LIMIT 1` no fim, para sobrar só ele.$$,
$$SELECT autor, data_hora, texto
FROM posts
WHERE texto ILIKE '%#pipocaogato%'
  AND data_hora < '2026-11-22 15:20'
ORDER BY data_hora DESC;$$),

(5, 4,
$$Resposta: Cíntia Moraes. A fotógrafa postou o último cochilo do Pipoca às 15h12, e o Urso Bolota aparece na foto. O post da Bruna, às 15h06, é mais antigo, e o do Rodrigo, às 15h15, fala da pipoca de comer.$$,
$$SELECT autor, data_hora, texto
FROM posts
WHERE texto ILIKE '%#pipocaogato%'
  AND data_hora < '2026-11-22 15:20'
ORDER BY data_hora DESC
LIMIT 1;$$),

-- Fase 6: O urso na foto (JOIN com horários)
(6, 1,
$$Na tabela `escala`, cada linha é um turno: o `posto`, o `inicio` e o `fim`. Quem vestiu a fantasia trabalhou no posto `Urso Bolota`. Veja esses turnos em ordem.$$,
$$SELECT *
FROM escala
WHERE posto = 'Urso Bolota'
ORDER BY inicio;$$),

(6, 2,
$$A escala só guarda o `pessoa_id`. O nome está em `pessoas`: junte as duas com `JOIN pessoas p ON p.id = e.pessoa_id`. E repare: a feira teve dois dias, sábado (21/11) e domingo (22/11). A foto é de domingo.$$,
$$SELECT p.nome, e.inicio, e.fim
FROM escala e
JOIN pessoas p ON p.id = e.pessoa_id
WHERE e.posto = 'Urso Bolota'
ORDER BY e.inicio;$$),

(6, 3,
$$Falta o horário da foto. O `BETWEEN` também funciona ao contrário: um horário entre duas colunas. Coloque na consulta da dica anterior `AND '2026-11-22 15:12:30' BETWEEN e.inicio AND e.fim` e sobra só o turno daquela hora.$$,
NULL),

(6, 4,
$$Resposta: Juca Pereira. No domingo, ele ficou na fantasia das 13h às 15h30. O Tiago Moura também fez um turno a partir das 13h, mas no sábado.$$,
$$SELECT p.nome, e.inicio, e.fim
FROM escala e
JOIN pessoas p ON p.id = e.pessoa_id
WHERE e.posto = 'Urso Bolota'
  AND '2026-11-22 15:12:30' BETWEEN e.inicio AND e.fim;$$),

-- Fase 7: A cesta de piquenique (UNION)
(7, 1,
$$Cada portão grava as passagens na sua tabela: `catraca_norte` e `catraca_sul`. As duas têm as mesmas colunas: quem passou (`pessoa_id`), quando e o `sentido`, que diz se a pessoa entrou ou saiu.$$,
$$SELECT *
FROM catraca_norte
LIMIT 20;$$),

(7, 2,
$$O `UNION` junta o resultado de duas consultas com as mesmas colunas, uma embaixo da outra. Assim você vê os dois portões de uma vez, no horário da cesta.$$,
$$SELECT 'Norte' AS portao, pessoa_id, data_hora, sentido
FROM catraca_norte
WHERE data_hora BETWEEN '2026-11-22 15:25' AND '2026-11-22 15:35'
UNION
SELECT 'Sul', pessoa_id, data_hora, sentido
FROM catraca_sul
WHERE data_hora BETWEEN '2026-11-22 15:25' AND '2026-11-22 15:35'
ORDER BY data_hora;$$),

(7, 3,
$$Dá para usar o `UNION` inteiro como uma tabela, entre parênteses, no `FROM`, e juntar com `pessoas` para ver os nomes. Mas cuidado: duas pessoas estavam entrando. Coloque `AND c.sentido = 'saída'`, com acento.$$,
$$SELECT p.nome, c.data_hora, c.sentido
FROM (
  SELECT pessoa_id, data_hora, sentido FROM catraca_norte
  UNION ALL
  SELECT pessoa_id, data_hora, sentido FROM catraca_sul
) c
JOIN pessoas p ON p.id = c.pessoa_id
WHERE c.data_hora BETWEEN '2026-11-22 15:25' AND '2026-11-22 15:35'
ORDER BY c.data_hora;$$),

(7, 4,
$$Resposta: Carla Dutra, Henrique Sá, Osvaldo Brito, Regina Albuquerque. A Regina e o Osvaldo saíram pelo Portão Norte; a Carla e o Henrique, pelo Sul. A Patrícia e o Hugo passaram na catraca nesse horário, mas entrando.$$,
$$SELECT p.nome, c.data_hora
FROM (
  SELECT pessoa_id, data_hora, sentido FROM catraca_norte
  UNION ALL
  SELECT pessoa_id, data_hora, sentido FROM catraca_sul
) c
JOIN pessoas p ON p.id = c.pessoa_id
WHERE c.sentido = 'saída'
  AND c.data_hora BETWEEN '2026-11-22 15:25' AND '2026-11-22 15:35'
ORDER BY c.data_hora;$$),

-- Fase 8: Um voto, muitos celulares (COUNT(DISTINCT) e HAVING)
(8, 1,
$$Os votos estão na tabela `votos`: quem votou (`pessoa_id`), em qual gato (`gato_id`), de qual `aparelho` e quando. Olhe as primeiras linhas.$$,
$$SELECT *
FROM votos
LIMIT 20;$$),

(8, 2,
$$Contar votos não basta: tem gente que vota muitas vezes do mesmo celular. Conte os aparelhos diferentes de cada pessoa com `COUNT(DISTINCT v.aparelho)`.$$,
$$SELECT p.nome, COUNT(*) AS votos, COUNT(DISTINCT v.aparelho) AS aparelhos
FROM votos v
JOIN pessoas p ON p.id = v.pessoa_id
GROUP BY p.nome
ORDER BY aparelhos DESC, votos DESC;$$),

(8, 3,
$$A Bruna, do fã-clube, votou de vários celulares, mas ela não saiu do parque. Fique só com os quatro suspeitos da fase anterior, com `p.nome IN (...)`, e use `HAVING COUNT(DISTINCT v.aparelho) > 1` para sobrar só quem quebrou a regra.$$,
NULL),

(8, 4,
$$Resposta: Regina Albuquerque. A dona da Duquesa votou 6 vezes na Duquesa, de 6 aparelhos diferentes. O Osvaldo votou 9 vezes, mas sempre do mesmo celular.$$,
$$SELECT p.nome, COUNT(DISTINCT v.aparelho) AS aparelhos
FROM votos v
JOIN pessoas p ON p.id = v.pessoa_id
WHERE p.nome IN ('Carla Dutra', 'Henrique Sá', 'Osvaldo Brito', 'Regina Albuquerque')
GROUP BY p.nome
HAVING COUNT(DISTINCT v.aparelho) > 1;$$);
