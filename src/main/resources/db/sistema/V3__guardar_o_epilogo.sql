-- O caso que está sendo jogado. O epílogo conta a solução, então fica aqui no
-- servidor e só vai para quem já resolveu o caso (veja GET /fases/atual):
-- se ficasse na página, qualquer um leria o fim no código-fonte.
CREATE TABLE caso (
    id       INTEGER     PRIMARY KEY CHECK (id = 1),
    titulo   VARCHAR(80) NOT NULL,
    epilogo  TEXT        NOT NULL
);

INSERT INTO caso (id, titulo, epilogo) VALUES (1, 'O sumiço do troféu',
'Caso encerrado! O culpado é Murilo Tavares, da equipe Commit Sem Push.

O projeto dele não compilava. Sem troféu, não haveria cerimônia, e a equipe ganharia mais um dia de prazo. Na quarta, ele achou o crachá do mentor Otávio no refeitório e guardou. Na sexta, comprou a mochila da promoção e um patinho de borracha, tapou a câmera com um adesivo e entrou na sala às 22h46 com o crachá do Otávio. Às 22h52, o próprio crachá dele registrou a volta ao Laboratório 3, de onde ele jurou nunca ter saído.

O Pato de Ouro foi encontrado no armário da equipe, dentro da mochila verde-limão. A cerimônia atrasou duas horas, mas aconteceu. Quack.');
