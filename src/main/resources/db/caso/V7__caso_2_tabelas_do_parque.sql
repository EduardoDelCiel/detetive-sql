-- Tabelas do caso 2, "Cadê o Pipoca?". Cada caso tem o seu schema no banco do
-- caso: o caso 1 usa o public, e este, o parque. O jogo põe o schema do caso
-- aberto no search_path, então o jogador escreve só SELECT * FROM pessoas.
-- A história e as regras dos dados estão em docs/planejamento/05-caso-2-cade-o-pipoca.md.

CREATE SCHEMA parque;

CREATE TABLE parque.pessoas (
    id     INTEGER      PRIMARY KEY,
    nome   VARCHAR(100) NOT NULL UNIQUE,
    papel  VARCHAR(20)  NOT NULL CHECK (papel IN ('visitante', 'dono de gato', 'funcionário',
                                                  'jurado', 'imprensa', 'organização'))
);

CREATE TABLE parque.gatos (
    id       INTEGER     PRIMARY KEY,
    nome     VARCHAR(30) NOT NULL UNIQUE,
    raca     VARCHAR(30) NOT NULL,
    cor      VARCHAR(30) NOT NULL,
    dono_id  INTEGER     NOT NULL REFERENCES parque.pessoas (id)
);

CREATE TABLE parque.posts (
    id         INTEGER      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    autor      VARCHAR(100) NOT NULL,
    data_hora  TIMESTAMP    NOT NULL,
    texto      TEXT         NOT NULL,
    curtidas   INTEGER      NOT NULL CHECK (curtidas >= 0)
);

CREATE TABLE parque.escala (
    id         INTEGER     GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    pessoa_id  INTEGER     NOT NULL REFERENCES parque.pessoas (id),
    posto      VARCHAR(30) NOT NULL CHECK (posto IN ('Urso Bolota', 'Bilheteria', 'Portão Norte', 'Portão Sul',
                                                     'Barraca de Pipoca', 'Roda-Gigante', 'Tenda dos Gatos',
                                                     'Limpeza', 'Enfermaria')),
    inicio     TIMESTAMP   NOT NULL,
    fim        TIMESTAMP   NOT NULL,
    CHECK (fim > inicio)
);

-- Cada portão tem a sua catraca, e cada catraca grava na sua própria tabela
CREATE TABLE parque.catraca_norte (
    id         INTEGER    GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    pessoa_id  INTEGER    NOT NULL REFERENCES parque.pessoas (id),
    data_hora  TIMESTAMP  NOT NULL,
    sentido    VARCHAR(7) NOT NULL CHECK (sentido IN ('entrada', 'saída'))
);

CREATE TABLE parque.catraca_sul (
    id         INTEGER    GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    pessoa_id  INTEGER    NOT NULL REFERENCES parque.pessoas (id),
    data_hora  TIMESTAMP  NOT NULL,
    sentido    VARCHAR(7) NOT NULL CHECK (sentido IN ('entrada', 'saída'))
);

CREATE TABLE parque.votos (
    id         INTEGER    GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    pessoa_id  INTEGER    NOT NULL REFERENCES parque.pessoas (id),
    gato_id    INTEGER    NOT NULL REFERENCES parque.gatos (id),
    aparelho   VARCHAR(9) NOT NULL CHECK (aparelho ~ '^[0-9A-F]{4}-[0-9A-F]{4}$'),
    data_hora  TIMESTAMP  NOT NULL
);

CREATE INDEX ON parque.posts (data_hora);
CREATE INDEX ON parque.escala (pessoa_id);
CREATE INDEX ON parque.catraca_norte (data_hora);
CREATE INDEX ON parque.catraca_sul (data_hora);
CREATE INDEX ON parque.votos (pessoa_id);

-- Descrições que o jogador vê ao explorar o banco
COMMENT ON TABLE parque.pessoas IS 'Todo mundo que passou pela Feira dos Bichanos: visitantes, donos de gato e equipe';
COMMENT ON COLUMN parque.pessoas.papel IS 'visitante, dono de gato, funcionário, jurado, imprensa ou organização';
COMMENT ON TABLE parque.gatos IS 'Os gatos do concurso Gato Mais Fofo do Ano';
COMMENT ON COLUMN parque.gatos.dono_id IS 'Quem trouxe o gato: o id da pessoa';
COMMENT ON TABLE parque.posts IS 'Posts da rede social com a hashtag #FeiraDosBichanos';
COMMENT ON COLUMN parque.posts.autor IS 'Nome de quem postou, como aparece na rede social';
COMMENT ON TABLE parque.escala IS 'Os turnos dos funcionários: quem ficou em cada posto, de que horas até que horas';
COMMENT ON COLUMN parque.escala.posto IS 'Onde a pessoa trabalhou. Urso Bolota é quem vestiu a fantasia do mascote';
COMMENT ON TABLE parque.catraca_norte IS 'Cada vez que alguém passou pela catraca do Portão Norte';
COMMENT ON TABLE parque.catraca_sul IS 'Cada vez que alguém passou pela catraca do Portão Sul';
COMMENT ON COLUMN parque.catraca_norte.sentido IS 'entrada: entrou no parque. saída: saiu do parque';
COMMENT ON COLUMN parque.catraca_sul.sentido IS 'entrada: entrou no parque. saída: saiu do parque';
COMMENT ON TABLE parque.votos IS 'Votos do público no app da feira, no domingo. Regra: cada pessoa vota de um aparelho só';
COMMENT ON COLUMN parque.votos.aparelho IS 'Código do celular ou tablet de onde saiu o voto';

-- O jogador lê as tabelas do parque, e mais nada do schema
GRANT USAGE ON SCHEMA parque TO detetive_jogador;
GRANT SELECT ON parque.pessoas, parque.gatos, parque.posts, parque.escala,
                parque.catraca_norte, parque.catraca_sul, parque.votos TO detetive_jogador;
