-- Tabelas do caso "O sumiço do troféu".
-- O desenho e as regras estão em docs/planejamento/03-tabelas.md.

CREATE TABLE pessoas (
    id      INTEGER      PRIMARY KEY,
    nome    VARCHAR(100) NOT NULL UNIQUE,
    cracha  VARCHAR(7)   NOT NULL UNIQUE CHECK (cracha ~ '^BZ-[01][0-9]{3}$'),
    funcao  VARCHAR(20)  NOT NULL CHECK (funcao IN ('participante', 'mentor', 'organização',
                                                    'segurança', 'limpeza', 'imprensa')),
    equipe  VARCHAR(40),
    -- Só participantes têm crachá BZ-1xxx e equipe
    CHECK ((funcao = 'participante') = (cracha LIKE 'BZ-1%')),
    CHECK ((funcao = 'participante') = (equipe IS NOT NULL))
);

CREATE TABLE acessos (
    id         INTEGER     GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    cracha     VARCHAR(7)  NOT NULL REFERENCES pessoas (cracha),
    local      VARCHAR(30) NOT NULL CHECK (local IN ('Portaria', 'Auditório', 'Refeitório', 'Lounge',
                                                     'Laboratório 1', 'Laboratório 2', 'Laboratório 3',
                                                     'Sala de Imprensa', 'Sala do Troféu')),
    data_hora  TIMESTAMP   NOT NULL,
    resultado  VARCHAR(8)  NOT NULL CHECK (resultado IN ('liberado', 'negado'))
);

CREATE TABLE depoimentos (
    id         INTEGER   GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    pessoa_id  INTEGER   NOT NULL REFERENCES pessoas (id),
    data_hora  TIMESTAMP NOT NULL,
    texto      TEXT      NOT NULL
);

CREATE TABLE compras (
    id         INTEGER      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    pessoa_id  INTEGER      NOT NULL REFERENCES pessoas (id),
    loja       VARCHAR(30)  NOT NULL CHECK (loja IN ('Loja Oficial', 'Lanchonete', 'Bar do Lounge')),
    produto    VARCHAR(60)  NOT NULL,
    valor      NUMERIC(8,2) NOT NULL CHECK (valor > 0),
    data_hora  TIMESTAMP    NOT NULL
);

CREATE INDEX ON acessos (local, data_hora);
CREATE INDEX ON acessos (cracha);
CREATE INDEX ON depoimentos (pessoa_id);
CREATE INDEX ON compras (pessoa_id);

-- Descrições que o jogador vê ao explorar o banco
COMMENT ON TABLE pessoas IS 'Todo mundo que estava no Bug Zero: participantes e equipe do evento';
COMMENT ON COLUMN pessoas.cracha IS 'Código do crachá. BZ-0xxx: equipe do evento. BZ-1xxx: participantes';
COMMENT ON COLUMN pessoas.equipe IS 'Time do participante. Vazio para a equipe do evento';
COMMENT ON TABLE acessos IS 'Cada vez que um crachá encostou numa porta. Não existe registro de saída';
COMMENT ON COLUMN acessos.resultado IS 'liberado: a porta abriu. negado: a porta continuou trancada';
COMMENT ON TABLE depoimentos IS 'O que cada pessoa contou à segurança depois do sumiço';
COMMENT ON TABLE compras IS 'Compras feitas no evento, pagas pelo app. Uma linha por item';
