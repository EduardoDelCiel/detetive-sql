-- Vários casos: o jogo vira uma campanha de casos em sequência, cada um com 4
-- fases. O caso 1 é O sumiço do troféu; o próximo só abre para quem resolveu
-- o anterior (veja CasoController).

-- Os casos. A história é a ficha que abre o caso; o epílogo conta a solução,
-- então fica aqui no servidor e só vai para quem resolveu. O esquema diz onde
-- ficam as tabelas do caso no banco do caso, e tabelas lista os nomes delas,
-- para as mensagens de erro.
CREATE TABLE casos (
    numero    INTEGER     PRIMARY KEY CHECK (numero > 0),
    titulo    VARCHAR(80) NOT NULL,
    lugar     VARCHAR(60) NOT NULL,
    esquema   VARCHAR(30) NOT NULL UNIQUE,
    tabelas   TEXT[]      NOT NULL,
    historia  TEXT        NOT NULL,
    epilogo   TEXT        NOT NULL
);

INSERT INTO casos (numero, titulo, lugar, esquema, tabelas, historia, epilogo)
SELECT 1, titulo, 'Bug Zero', 'public', ARRAY['pessoas', 'acessos', 'depoimentos', 'compras'],
$$Sexta-feira, 13 de novembro de 2026. Última noite do Bug Zero, a maratona de programação mais barulhenta do país.

Amanhã, às 10h, a equipe campeã levaria para casa o Pato de Ouro: um patinho de borracha de bronze banhado a ouro, com 4 kg de pura tradição.

Às 23h01, na ronda do segurança, o pedestal estava vazio. No lugar do troféu, um patinho de borracha comum e um bilhete: "Quack." A câmera do corredor estava coberta por um adesivo.

Mas o prédio lembra de tudo: cada crachá que encosta numa porta, cada compra feita no evento, cada depoimento dado à segurança. Você tem acesso ao banco de dados. Descubra quem levou o pato antes da cerimônia.$$,
       epilogo
FROM caso;

DROP TABLE caso;

-- As fases ganham o caso e a ordem dentro dele (1 a 4). O número continua único
-- no jogo todo: o caso 2 usa as fases 5 a 8, o caso 3, 9 a 12, e assim por
-- diante. Assim, as dicas, o progresso, as consultas e as respostas continuam
-- ligados à fase pelo número, como antes.
ALTER TABLE fases ADD COLUMN caso INTEGER REFERENCES casos (numero);
ALTER TABLE fases ADD COLUMN ordem INTEGER CHECK (ordem BETWEEN 1 AND 4);
UPDATE fases SET caso = 1, ordem = numero;
ALTER TABLE fases ALTER COLUMN caso SET NOT NULL;
ALTER TABLE fases ALTER COLUMN ordem SET NOT NULL;
ALTER TABLE fases ADD UNIQUE (caso, ordem);

-- Além de crachás e nomes de pessoas, uma resposta pode ser um texto qualquer,
-- como o nome de um lugar
ALTER TABLE fases DROP CONSTRAINT fases_tipo_resposta_check;
ALTER TABLE fases ADD CHECK (tipo_resposta IN ('cracha', 'nome', 'texto'));

-- As tentativas passam a ser de um caso. O número da tentativa continua único
-- por jogador, no jogo todo. Treino é jogar de novo uma fase que a pessoa já
-- alcançou: não vale no ranking e termina quando a fase é resolvida.
ALTER TABLE tentativas ADD COLUMN caso INTEGER NOT NULL DEFAULT 1 REFERENCES casos (numero);
ALTER TABLE tentativas ALTER COLUMN caso DROP DEFAULT;
ALTER TABLE tentativas ADD COLUMN treino BOOLEAN NOT NULL DEFAULT false;
DROP INDEX uma_tentativa_aberta_por_jogador;
CREATE UNIQUE INDEX uma_investigacao_aberta_por_caso ON tentativas (jogador_id, caso)
    WHERE terminou_em IS NULL AND NOT treino;

-- Com vários casos, cada tentativa aberta tem a sua fase aberta
DROP INDEX uma_fase_aberta_por_jogador;
CREATE UNIQUE INDEX uma_fase_aberta_por_tentativa ON progresso (jogador_id, tentativa) WHERE concluida_em IS NULL;

-- A tentativa que o jogador está jogando agora: a do caso que ele abriu no mapa,
-- ou o treino de uma fase. Quem já jogava fica na tentativa mais recente.
ALTER TABLE jogadores ADD COLUMN tentativa_atual INTEGER;
UPDATE jogadores j SET tentativa_atual = (SELECT max(t.numero) FROM tentativas t WHERE t.jogador_id = j.id);
ALTER TABLE jogadores ADD FOREIGN KEY (id, tentativa_atual) REFERENCES tentativas (jogador_id, numero);
