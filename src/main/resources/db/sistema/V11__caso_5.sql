-- Caso 5, "Nevasca no Hotel Pico Gelado", no hotel do alto da Serra Branca: o caso,
-- as 4 fases (17 a 20) e as dicas. As tabelas ficam no schema hotel do banco do caso
-- (migrações V13 e V14 de db/caso). A história e as fases estão em
-- docs/planejamento/08-caso-5-nevasca-no-hotel-pico-gelado.md.
-- resposta_hash é o SHA-256 da forma canônica da resposta certa (veja FormaCanonica).

INSERT INTO casos (numero, titulo, lugar, esquema, tabelas, historia, epilogo) VALUES
(5, 'Nevasca no Hotel Pico Gelado', 'Hotel Pico Gelado', 'hotel',
ARRAY['pessoas', 'passagens', 'salas', 'temperaturas', 'neve', 'aparelhos', 'conexoes'],
$$Sexta-feira, 18 de dezembro de 2026. O Hotel Pico Gelado fica no alto da Serra Branca, a 3.200 metros, onde neva até no verão, e só se chega lá de teleférico. Nesta noite, o dono do hotel, Bento Valadares, o rei dos livros de mistério, lança o livro novo, "O Último Inverno", numa festa com a editora, uma crítica, um escritor rival e o sobrinho.

Às 18h, uma nevasca fechou o teleférico, e ninguém mais desceu a montanha. Às 23h10, como fazia toda noite, o Bento saiu pela Porta da Neve para a caminhada de meia hora até o Mirante do Abismo, na beira do penhasco atrás do hotel. Ele nunca voltou.

Às 7h, quando o dia clareou, o gerente Ivo viu pela janela do Saguão: pegadas na neve que vão até a beira do abismo, e nenhuma que volta. Lá na beira, o cachecol vermelho do Bento.

Foi um acidente? Alguém foi atrás dele? O hotel guarda tudo: cada passagem pela Porta da Neve, a temperatura de cada sala, o medidor de neve do pátio e o Wi-Fi, que anota cada aparelho que se conecta. Você tem acesso ao banco de dados. Descubra o que aconteceu com o rei dos livros de mistério.$$,
$$Caso encerrado! O Bento Valadares está vivo. Ele passou a noite escondido no Observatório, com o aquecedor ligado, e o ajudante dele foi o mordomo, Anselmo Rocha.

Fazia anos que os livros do Bento vendiam cada vez menos, e a editora ia encerrar o contrato. Então ele teve uma ideia digna dos próprios livros: um escritor que some numa nevasca, na noite do lançamento, vira notícia no país inteiro, e o livro novo vende como nunca. Um mês antes, ele mudou o testamento e deixou os direitos dos livros para o Anselmo. O combinado era dividir o dinheiro.

Às 23h10, o Bento saiu pela Porta da Neve, deu a volta no hotel e se trancou no Observatório, fechado no inverno. Às 23h43, ligou o aquecedor, e a neve forte cobriu as pegadas dele. Quinze para a uma, o Anselmo levou sopa e cobertores. Às 3h12, com a neve já parada, o mordomo calçou as botas reservas do patrão, andou até o abismo, largou o cachecol vermelho na beira e voltou de costas, pisando nas próprias pegadas.

O plano tinha dois furos. As pegadas não tinham neve dentro, e o Bento não largou o celular: passou a noite lendo as notícias sobre o próprio sumiço.

E os três da primeira fase? O Caio foi atrás do tio para pedir dinheiro emprestado, a Dalva quis fotos da nevasca para a coluna dela no jornal, e o Otto, que tinha discutido com o Bento na festa, foi ver se o teleférico já descia, para ir embora.

Quando o teleférico voltou a funcionar, a polícia subiu e encontrou o Bento enrolado num cobertor, lendo no celular a manchete: "Livro de Bento Valadares esgota em todo o país". Agora ele vai ter muito o que explicar à editora, à polícia e aos leitores. E o Anselmo pediu demissão: disse que nunca mais quer ver neve na vida.$$);

INSERT INTO fases (numero, caso, ordem, titulo, conceito, pista, tabelas, tipo_resposta, resposta_lista, resposta_hash) VALUES
(17, 5, 1, 'Quem seguiu o Bento', 'WITH',
'O Bento saiu pela Porta da Neve às 23h10 e não voltou. A tabela passagens anota cada vez que alguém passa pela porta: a saída, para a neve, e a entrada, de volta para dentro. Quem mais saiu para a neve até meia hora depois do Bento?

Responda com os nomes completos, separados por vírgula.

Dica: o WITH guarda uma consulta com um nome. Guarde nele a hora da saída do Bento e compare as outras saídas com ela.',
ARRAY['pessoas', 'passagens'], 'nome', true,
'deeea29a660b1076b8a2e278b29fc4db506a7e220557e06338d3f9bb8077ba0d'),

(18, 5, 2, 'A sala que esquentou', 'ROW_NUMBER',
'Os três voltaram para dentro antes da meia-noite, e cada um tem uma desculpa. Mas o gerente Ivo achou outra coisa estranha. No inverno, algumas salas ficam trancadas, com o aquecedor desligado (a tabela salas diz quais). Só que, de manhã, uma delas estava quentinha. Cada termostato só manda a temperatura quando ela muda meio grau, ou a cada 2 horas: a temperatura de uma sala às 7h é a da última leitura até as 7h. Qual sala fechada no inverno estava acima de 15 graus às 7h?

Responda com o nome da sala.

Dica: o ROW_NUMBER numera as leituras de cada sala. Numere da mais recente para a mais antiga e fique com a número 1.',
ARRAY['pessoas', 'passagens', 'salas', 'temperaturas'], 'texto', false,
'f43cdabb141ee5dbe993f24b68fc9deca1d4168b9b971ca308404dbd8cbb8840'),

(19, 5, 3, 'A neve não mente', 'LAG',
'Alguém ligou o aquecedor numa sala trancada. E as pegadas até o abismo? O Ivo olhou de perto: elas não têm nem um floquinho de neve dentro. Então foram feitas depois que a neve parou de cair de vez. O medidor de neve do pátio anota a altura da neve a cada 10 minutos. Quem saiu pela Porta da Neve depois que a neve parou de vez e antes das 7h, quando o Ivo viu as pegadas?

Responda com os nomes completos, separados por vírgula.

Dica: o LAG traz o valor da linha anterior. A altura menos a altura anterior é quanto nevou em cada 10 minutos.',
ARRAY['pessoas', 'passagens', 'salas', 'temperaturas', 'neve'], 'nome', true,
'c455d55188c913e8f561048873978dce7900a81ce907ee83963e596ec2dc41ed'),

(20, 5, 4, 'O aquecedor do Observatório', 'Várias etapas com WITH',
'O mordomo Anselmo fez as pegadas falsas. Mas para quem? Falta descobrir quem ligou o aquecedor do Observatório, e o Wi-Fi do hotel chega até lá. Ache a primeira leitura do Observatório mais quente que a leitura anterior: o aquecedor foi ligado entre essas duas leituras. De quem é o aparelho que se conectou ao Wi-Fi do Observatório nesse intervalo?

Responda com o nome completo do dono do aparelho.',
ARRAY['pessoas', 'passagens', 'salas', 'temperaturas', 'neve', 'aparelhos', 'conexoes'], 'nome', false,
'9c362023c7251402b6b745401810de3a1b04ea60b1010789d1b13d2c55367548');

INSERT INTO dicas (fase, numero, texto, consulta) VALUES

-- Fase 17: Quem seguiu o Bento (WITH)
(17, 1,
$$Comece pelo Bento: junte `passagens` com `pessoas` e veja as passagens dele pela Porta da Neve.$$,
$$SELECT p.nome, pa.sentido, pa.data_hora
FROM passagens pa
JOIN pessoas p ON p.id = pa.pessoa_id
WHERE p.nome = 'Bento Valadares';$$),

(17, 2,
$$O `WITH` dá um nome a uma consulta, e a consulta principal usa esse nome como se fosse uma tabela. Aqui, `saida_do_bento` guarda a hora em que ele saiu. Para somar meia hora a uma data, use `+ INTERVAL '30 minutes'`.$$,
$$WITH saida_do_bento AS (
    SELECT pa.data_hora AS hora
    FROM passagens pa
    JOIN pessoas p ON p.id = pa.pessoa_id
    WHERE p.nome = 'Bento Valadares'
      AND pa.sentido = 'saída'
)
SELECT hora, hora + INTERVAL '30 minutes' AS meia_hora_depois
FROM saida_do_bento;$$),

(17, 3,
$$Agora junte as passagens com `saida_do_bento`, com a condição de horário no `ON`: `pa.data_hora > s.hora AND pa.data_hora <= s.hora + INTERVAL '30 minutes'`. Use `>`, e não `>=`: senão, o próprio Bento entra na lista. E só valem as saídas: quem entrou nessa meia hora estava voltando.$$,
NULL),

(17, 4,
$$Resposta: Caio Valadares, Dalva Pires, Otto Brandão. A Rosa só entrou às 23h12: estava voltando para dentro. E o Hélio saiu às 23h06, antes do Bento, e voltou às 23h09.$$,
$$WITH saida_do_bento AS (
    SELECT pa.data_hora AS hora
    FROM passagens pa
    JOIN pessoas p ON p.id = pa.pessoa_id
    WHERE p.nome = 'Bento Valadares'
      AND pa.sentido = 'saída'
)
SELECT p.nome, pa.data_hora
FROM passagens pa
JOIN pessoas p ON p.id = pa.pessoa_id
JOIN saida_do_bento s ON pa.data_hora > s.hora
                     AND pa.data_hora <= s.hora + INTERVAL '30 minutes'
WHERE pa.sentido = 'saída'
ORDER BY pa.data_hora;$$),

-- Fase 18: A sala que esquentou (ROW_NUMBER)
(18, 1,
$$As salas fechadas no inverno estão na tabela `salas`. Junte com `temperaturas` para ver as leituras delas, sala por sala.$$,
$$SELECT t.sala, t.data_hora, t.graus
FROM temperaturas t
JOIN salas s ON s.nome = t.sala
WHERE s.situacao = 'fechada no inverno'
ORDER BY t.sala, t.data_hora;$$),

(18, 2,
$$O `ROW_NUMBER() OVER (PARTITION BY sala ORDER BY data_hora DESC)` numera as leituras: o `PARTITION BY` recomeça a conta em cada sala, e o `ORDER BY ... DESC` dá o número 1 à mais recente. Fique com as leituras até as 7h.$$,
$$SELECT sala, data_hora, graus,
       ROW_NUMBER() OVER (PARTITION BY sala ORDER BY data_hora DESC) AS posicao
FROM temperaturas
WHERE data_hora <= '2026-12-19 07:00'
ORDER BY sala, posicao;$$),

(18, 3,
$$O `WHERE` não enxerga a `posicao`: ele roda antes do `ROW_NUMBER`. Ponha a consulta numerada num `WITH` e, na consulta principal, use `WHERE posicao = 1`. Depois, junte com `salas` para ficar só com as fechadas no inverno.$$,
NULL),

(18, 4,
$$Resposta: Observatório. Na última leitura antes das 7h, às 6h40, ele estava a 20,7 graus: alguém ligou o aquecedor. A Capela começou a noite a 17,5 graus, aquecida para as fotos do lançamento, mas fechou às 19h30 e esfriou: às 7h, estava a 3,7.$$,
$$WITH ultimas AS (
    SELECT sala, data_hora, graus,
           ROW_NUMBER() OVER (PARTITION BY sala ORDER BY data_hora DESC) AS posicao
    FROM temperaturas
    WHERE data_hora <= '2026-12-19 07:00'
)
SELECT u.sala, u.data_hora, u.graus
FROM ultimas u
JOIN salas s ON s.nome = u.sala
WHERE u.posicao = 1
  AND s.situacao = 'fechada no inverno'
  AND u.graus > 15;$$),

-- Fase 19: A neve não mente (LAG)
(19, 1,
$$Veja o medidor de neve: a altura sobe enquanto neva e fica igual quando a neve para.$$,
$$SELECT *
FROM neve
ORDER BY data_hora;$$),

(19, 2,
$$O `LAG(altura_cm) OVER (ORDER BY data_hora)` traz a altura da medida anterior. A altura menos a anterior é quanto nevou nesses 10 minutos.$$,
$$SELECT data_hora, altura_cm,
       altura_cm - LAG(altura_cm) OVER (ORDER BY data_hora) AS nevou
FROM neve
ORDER BY data_hora;$$),

(19, 3,
$$Cuidado: a neve deu uma pausa e depois voltou. A hora que importa é a da última medida em que nevou alguma coisa. Ponha a consulta do `LAG` num `WITH` e pegue o `MAX(data_hora)` das linhas com `nevou > 0`. Depois, procure as saídas depois dessa hora e antes de `'2026-12-19 07:00'`.$$,
NULL),

(19, 4,
$$Resposta: Anselmo Rocha. A neve parou de vez às 2h50, e o Anselmo saiu às 3h12 e voltou às 3h41. A Graça saiu à 1h18, na pausa da neve, para buscar lenha: a neve voltou à 1h40 e cobriu as pegadas dela.$$,
$$WITH medidas AS (
    SELECT data_hora,
           altura_cm - LAG(altura_cm) OVER (ORDER BY data_hora) AS nevou
    FROM neve
),
parou AS (
    SELECT MAX(data_hora) AS hora
    FROM medidas
    WHERE nevou > 0
)
SELECT p.nome, pa.data_hora
FROM passagens pa
JOIN pessoas p ON p.id = pa.pessoa_id
JOIN parou ON pa.data_hora > parou.hora
WHERE pa.sentido = 'saída'
  AND pa.data_hora < '2026-12-19 07:00';$$),

-- Fase 20: O aquecedor do Observatório (várias etapas com WITH)
(20, 1,
$$Veja as leituras do Observatório em ordem. A temperatura desce devagar a noite toda... até que sobe.$$,
$$SELECT data_hora, graus
FROM temperaturas
WHERE sala = 'Observatório'
ORDER BY data_hora;$$),

(20, 2,
$$Com o `LAG`, ponha ao lado de cada leitura a temperatura e a hora da leitura anterior. A primeira linha com `graus > graus_antes` é a primeira que subiu: o aquecedor foi ligado entre `hora_antes` e a `data_hora` dessa linha.$$,
$$SELECT data_hora, graus,
       LAG(graus) OVER (ORDER BY data_hora) AS graus_antes,
       LAG(data_hora) OVER (ORDER BY data_hora) AS hora_antes
FROM temperaturas
WHERE sala = 'Observatório'
ORDER BY data_hora;$$),

(20, 3,
$$Faça em etapas, com dois `WITH` separados por vírgula: `leituras`, com o `LAG`, e `esquentou`, com a primeira linha que subiu (`ORDER BY data_hora LIMIT 1`). Na consulta principal, junte `conexoes`, `aparelhos` e `pessoas`, e fique com as conexões do Observatório entre a `hora_antes` e a `data_hora` de `esquentou`.$$,
NULL),

(20, 4,
$$Resposta: Bento Valadares. Às 22h01, o Observatório estava a 2,5 graus, e às 23h45 já estava a 3,6: o aquecedor foi ligado entre as duas leituras. Nesse intervalo, só um aparelho se conectou lá: o celular do Bento, às 23h41. O rei dos livros de mistério está vivo!$$,
$$WITH leituras AS (
    SELECT data_hora, graus,
           LAG(graus) OVER (ORDER BY data_hora) AS graus_antes,
           LAG(data_hora) OVER (ORDER BY data_hora) AS hora_antes
    FROM temperaturas
    WHERE sala = 'Observatório'
),
esquentou AS (
    SELECT hora_antes, data_hora
    FROM leituras
    WHERE graus > graus_antes
    ORDER BY data_hora
    LIMIT 1
)
SELECT p.nome, c.aparelho, c.data_hora
FROM conexoes c
JOIN aparelhos a ON a.codigo = c.aparelho
JOIN pessoas p ON p.id = a.pessoa_id
JOIN esquentou e ON c.data_hora > e.hora_antes
                AND c.data_hora < e.data_hora
WHERE c.sala = 'Observatório';$$);
