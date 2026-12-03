-- Tabelas do banco do sistema: o que a API guarda sobre as partidas.
-- O jogador nunca consulta este banco.

-- As fases do caso. A resposta certa fica só como hash SHA-256 da forma
-- canônica (docs/planejamento/02-fases.md): não fica à mostra nem no
-- repositório nem no banco.
CREATE TABLE fases (
    numero          INTEGER     PRIMARY KEY CHECK (numero > 0),
    titulo          VARCHAR(60) NOT NULL,
    conceito        VARCHAR(40) NOT NULL,
    pista           TEXT        NOT NULL,
    tabelas         TEXT[]      NOT NULL,
    tipo_resposta   VARCHAR(6)  NOT NULL CHECK (tipo_resposta IN ('cracha', 'nome')),
    resposta_lista  BOOLEAN     NOT NULL,
    resposta_hash   CHAR(64)    NOT NULL
);

-- Quem está jogando. O token só fica com o jogador; aqui fica o hash dele.
CREATE TABLE jogadores (
    id           BIGINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    nome         VARCHAR(30) NOT NULL,
    token_hash   CHAR(64)    NOT NULL UNIQUE,
    comecou_em   TIMESTAMPTZ NOT NULL DEFAULT now(),
    terminou_em  TIMESTAMPTZ
);

-- Uma linha por fase liberada. A fase atual é a única ainda não concluída.
CREATE TABLE progresso (
    jogador_id    BIGINT      NOT NULL REFERENCES jogadores (id),
    fase          INTEGER     NOT NULL REFERENCES fases (numero),
    liberada_em   TIMESTAMPTZ NOT NULL DEFAULT now(),
    concluida_em  TIMESTAMPTZ,
    PRIMARY KEY (jogador_id, fase)
);
CREATE UNIQUE INDEX uma_fase_aberta_por_jogador ON progresso (jogador_id) WHERE concluida_em IS NULL;

-- Cada SQL que o jogador mandou e como terminou. O ranking conta estas linhas.
CREATE TABLE consultas (
    id            BIGINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    jogador_id    BIGINT      NOT NULL REFERENCES jogadores (id),
    fase          INTEGER     REFERENCES fases (numero),    -- vazia depois que o jogador terminou
    comando       TEXT        NOT NULL,
    deu_certo     BOOLEAN     NOT NULL,
    linhas        INTEGER,                                   -- quantas linhas voltaram, se deu certo
    erro          TEXT,                                      -- a mensagem mostrada, se deu errado
    executada_em  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ON consultas (jogador_id);

-- Cada resposta que o jogador mandou, certa ou errada.
CREATE TABLE respostas (
    id          BIGINT      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    jogador_id  BIGINT      NOT NULL REFERENCES jogadores (id),
    fase        INTEGER     NOT NULL REFERENCES fases (numero),
    resposta    TEXT        NOT NULL,
    acertou     BOOLEAN     NOT NULL,
    enviada_em  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ON respostas (jogador_id);
