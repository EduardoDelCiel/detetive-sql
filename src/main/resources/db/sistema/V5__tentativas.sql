-- Tentativas: cada vez que o jogador investiga o caso do começo ao fim é uma
-- tentativa. A primeira começa no cadastro; depois de resolver o caso, ele pode
-- tentar de novo, com o relógio, as consultas, as dicas e os erros zerados. O
-- ranking fica com a melhor tentativa de cada jogador.

CREATE TABLE tentativas (
    jogador_id   BIGINT      NOT NULL REFERENCES jogadores (id),
    numero       INTEGER     NOT NULL CHECK (numero > 0),
    comecou_em   TIMESTAMPTZ NOT NULL DEFAULT now(),
    terminou_em  TIMESTAMPTZ,
    PRIMARY KEY (jogador_id, numero)
);
-- Cada jogador tem no máximo uma tentativa em andamento
CREATE UNIQUE INDEX uma_tentativa_aberta_por_jogador ON tentativas (jogador_id) WHERE terminou_em IS NULL;

-- Quem já jogava fica com a tentativa 1, com os horários que já tinha
INSERT INTO tentativas (jogador_id, numero, comecou_em, terminou_em)
SELECT id, 1, comecou_em, terminou_em FROM jogadores;

-- O relógio passa a ser de cada tentativa. No jogador fica só a hora do cadastro.
ALTER TABLE jogadores DROP COLUMN terminou_em;
ALTER TABLE jogadores RENAME COLUMN comecou_em TO cadastrado_em;

-- O progresso, as consultas, as respostas e as dicas abertas passam a ser de uma
-- tentativa. O que já existia é da tentativa 1.
ALTER TABLE progresso ADD COLUMN tentativa INTEGER NOT NULL DEFAULT 1;
ALTER TABLE progresso ALTER COLUMN tentativa DROP DEFAULT;
ALTER TABLE progresso DROP CONSTRAINT progresso_pkey;
ALTER TABLE progresso ADD PRIMARY KEY (jogador_id, tentativa, fase);
ALTER TABLE progresso ADD FOREIGN KEY (jogador_id, tentativa) REFERENCES tentativas (jogador_id, numero);

ALTER TABLE consultas ADD COLUMN tentativa INTEGER NOT NULL DEFAULT 1;
ALTER TABLE consultas ALTER COLUMN tentativa DROP DEFAULT;
ALTER TABLE consultas ADD FOREIGN KEY (jogador_id, tentativa) REFERENCES tentativas (jogador_id, numero);

ALTER TABLE respostas ADD COLUMN tentativa INTEGER NOT NULL DEFAULT 1;
ALTER TABLE respostas ALTER COLUMN tentativa DROP DEFAULT;
ALTER TABLE respostas ADD FOREIGN KEY (jogador_id, tentativa) REFERENCES tentativas (jogador_id, numero);

ALTER TABLE dicas_abertas ADD COLUMN tentativa INTEGER NOT NULL DEFAULT 1;
ALTER TABLE dicas_abertas ALTER COLUMN tentativa DROP DEFAULT;
ALTER TABLE dicas_abertas DROP CONSTRAINT dicas_abertas_pkey;
ALTER TABLE dicas_abertas ADD PRIMARY KEY (jogador_id, tentativa, fase, numero);
ALTER TABLE dicas_abertas ADD FOREIGN KEY (jogador_id, tentativa) REFERENCES tentativas (jogador_id, numero);
