-- Tabelas do caso 4, "Morte no Expresso Aurora". Cada caso tem o seu schema no
-- banco do caso: este usa o trem. O jogo põe o schema do caso aberto no
-- search_path, então o jogador escreve só SELECT * FROM bilhetes.
-- A história e as regras dos dados estão em docs/planejamento/07-caso-4-morte-no-expresso-aurora.md.

CREATE SCHEMA trem;

CREATE TABLE trem.pessoas (
    id     INTEGER      PRIMARY KEY,
    nome   VARCHAR(100) NOT NULL UNIQUE,
    papel  VARCHAR(20)  NOT NULL CHECK (papel IN ('anfitrião', 'convidado', 'passageiro', 'tripulação'))
);

-- As cinco estações da viagem, na ordem do trajeto
CREATE TABLE trem.paradas (
    estacao  VARCHAR(30) PRIMARY KEY,
    chegada  TIMESTAMP,
    partida  TIMESTAMP,
    CHECK (chegada IS NOT NULL OR partida IS NOT NULL),
    CHECK (partida > chegada)
);

-- As cabines ficam nos vagões 2 e 3. Duas cabines vizinhas dividem uma porta interna
CREATE TABLE trem.cabines (
    numero         INTEGER    PRIMARY KEY CHECK (numero BETWEEN 1 AND 24),
    vagao          INTEGER    NOT NULL CHECK (vagao IN (2, 3)),
    porta_interna  VARCHAR(3) NOT NULL
);

CREATE TABLE trem.bilhetes (
    id         INTEGER     GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    pessoa_id  INTEGER     NOT NULL REFERENCES trem.pessoas (id),
    origem     VARCHAR(30) NOT NULL REFERENCES trem.paradas (estacao),
    destino    VARCHAR(30) NOT NULL REFERENCES trem.paradas (estacao),
    cabine     INTEGER     REFERENCES trem.cabines (numero),
    CHECK (destino <> origem)
);

-- O vagão-restaurante: cada linha é um item pago
CREATE TABLE trem.consumos (
    id         INTEGER      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    pessoa_id  INTEGER      REFERENCES trem.pessoas (id),
    item       VARCHAR(40)  NOT NULL,
    valor      NUMERIC(6,2) NOT NULL CHECK (valor > 0),
    data_hora  TIMESTAMP    NOT NULL
);

-- O serviço de cabine: o comissário do vagão leva o pedido até a porta
CREATE TABLE trem.pedidos (
    id            INTEGER     GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    cabine        INTEGER     NOT NULL REFERENCES trem.cabines (numero),
    item          VARCHAR(40) NOT NULL,
    pedido_em     TIMESTAMP   NOT NULL,
    entregue_em   TIMESTAMP   NOT NULL,
    entregue_por  INTEGER     NOT NULL REFERENCES trem.pessoas (id),
    CHECK (entregue_em > pedido_em)
);

CREATE TABLE trem.fechaduras (
    id         INTEGER   GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    cabine     INTEGER   NOT NULL REFERENCES trem.cabines (numero),
    pessoa_id  INTEGER   NOT NULL REFERENCES trem.pessoas (id),
    data_hora  TIMESTAMP NOT NULL
);

CREATE INDEX ON trem.bilhetes (pessoa_id);
CREATE INDEX ON trem.consumos (data_hora);
CREATE INDEX ON trem.fechaduras (cabine, data_hora);

-- Descrições que o jogador vê ao explorar o banco
COMMENT ON TABLE trem.pessoas IS 'Todo mundo que aparece nos registros do Expresso Aurora, na noite de 5 para 6 de dezembro';
COMMENT ON COLUMN trem.pessoas.papel IS 'anfitrião (o Augusto), convidado (da festa do Augusto), passageiro ou tripulação';
COMMENT ON TABLE trem.paradas IS 'As cinco estações da viagem: quando o trem chega a cada uma e quando parte';
COMMENT ON COLUMN trem.paradas.chegada IS 'Quando o trem chega à estação. Vazio (NULL) na primeira estação, de onde ele sai';
COMMENT ON COLUMN trem.paradas.partida IS 'Quando o trem sai da estação. Vazio (NULL) na última estação, onde a viagem termina';
COMMENT ON TABLE trem.cabines IS 'As 24 cabines: 1 a 12 no vagão 2 e 13 a 24 no vagão 3';
COMMENT ON COLUMN trem.cabines.porta_interna IS 'A porta interna que a cabine divide com a vizinha, sem fechadura de cartão: as duas cabines têm o mesmo código';
COMMENT ON TABLE trem.bilhetes IS 'As passagens: quem viajou, onde embarcou (origem), onde desembarcou (destino) e a cabine';
COMMENT ON COLUMN trem.bilhetes.cabine IS 'O número da cabine. Vazio (NULL): passagem de poltrona, no vagão 4';
COMMENT ON TABLE trem.consumos IS 'Tudo o que foi pago no vagão-restaurante, aberto das 19h à 1h e das 6h às 6h55';
COMMENT ON COLUMN trem.consumos.pessoa_id IS 'Quem pagou. Vazio (NULL): pago em dinheiro, sem nome';
COMMENT ON TABLE trem.pedidos IS 'Os pedidos das cabines: o que foi pedido, quando, quando chegou e quem levou';
COMMENT ON COLUMN trem.pedidos.entregue_por IS 'O comissário que levou o pedido até a cabine (o id dele em pessoas)';
COMMENT ON TABLE trem.fechaduras IS 'Cada vez que um cartão abriu a porta de uma cabine por fora. Por dentro, a porta abre sem cartão, e isso não fica anotado';
COMMENT ON COLUMN trem.fechaduras.pessoa_id IS 'O dono do cartão. Os comissários e o chefe do trem têm cartão-mestre, que abre qualquer cabine';

-- O jogador lê as tabelas do trem, e mais nada do schema
GRANT USAGE ON SCHEMA trem TO detetive_jogador;
GRANT SELECT ON trem.pessoas, trem.paradas, trem.cabines, trem.bilhetes, trem.consumos, trem.pedidos,
                trem.fechaduras TO detetive_jogador;
