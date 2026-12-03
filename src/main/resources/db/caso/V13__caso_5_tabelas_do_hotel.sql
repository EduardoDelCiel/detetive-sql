-- Tabelas do caso 5, "Nevasca no Hotel Pico Gelado". Cada caso tem o seu schema no
-- banco do caso: este usa o hotel. O jogo põe o schema do caso aberto no
-- search_path, então o jogador escreve só SELECT * FROM passagens.
-- A história e as regras dos dados estão em docs/planejamento/08-caso-5-nevasca-no-hotel-pico-gelado.md.

CREATE SCHEMA hotel;

CREATE TABLE hotel.pessoas (
    id     INTEGER      PRIMARY KEY,
    nome   VARCHAR(100) NOT NULL UNIQUE,
    papel  VARCHAR(20)  NOT NULL CHECK (papel IN ('dono', 'convidado', 'hóspede', 'funcionário'))
);

-- A Porta da Neve, a única porta do hotel aberta no inverno: cada passagem, para fora e para dentro
CREATE TABLE hotel.passagens (
    id         INTEGER    GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    pessoa_id  INTEGER    NOT NULL REFERENCES hotel.pessoas (id),
    sentido    VARCHAR(7) NOT NULL CHECK (sentido IN ('saída', 'entrada')),
    data_hora  TIMESTAMP  NOT NULL
);

CREATE TABLE hotel.salas (
    nome      VARCHAR(30) PRIMARY KEY,
    situacao  VARCHAR(20) NOT NULL CHECK (situacao IN ('aberta', 'fechada no inverno'))
);

-- Os termostatos: cada um manda a temperatura da sala quando ela muda meio grau, ou a cada 2 horas
CREATE TABLE hotel.temperaturas (
    id         INTEGER      GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    sala       VARCHAR(30)  NOT NULL REFERENCES hotel.salas (nome),
    data_hora  TIMESTAMP    NOT NULL,
    graus      NUMERIC(4,1) NOT NULL,
    UNIQUE (sala, data_hora)
);

-- O medidor de neve do pátio: a altura da neve a cada 10 minutos
CREATE TABLE hotel.neve (
    data_hora  TIMESTAMP    PRIMARY KEY,
    altura_cm  NUMERIC(5,1) NOT NULL CHECK (altura_cm >= 0)
);

CREATE TABLE hotel.aparelhos (
    codigo     VARCHAR(10) PRIMARY KEY,
    pessoa_id  INTEGER     NOT NULL REFERENCES hotel.pessoas (id),
    tipo       VARCHAR(10) NOT NULL CHECK (tipo IN ('celular', 'notebook', 'tablet'))
);

-- O Wi-Fi: cada vez que um aparelho se conectou ao ponto de acesso de uma sala
CREATE TABLE hotel.conexoes (
    id         INTEGER     GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    aparelho   VARCHAR(10) NOT NULL REFERENCES hotel.aparelhos (codigo),
    sala       VARCHAR(30) NOT NULL REFERENCES hotel.salas (nome),
    data_hora  TIMESTAMP   NOT NULL
);

CREATE INDEX ON hotel.passagens (data_hora);
CREATE INDEX ON hotel.aparelhos (pessoa_id);
CREATE INDEX ON hotel.conexoes (sala, data_hora);

-- Descrições que o jogador vê ao explorar o banco
COMMENT ON TABLE hotel.pessoas IS 'Todo mundo que passou a noite de 18 para 19 de dezembro no Hotel Pico Gelado, preso pela nevasca';
COMMENT ON COLUMN hotel.pessoas.papel IS 'dono (o Bento), convidado (do lançamento do livro), hóspede ou funcionário';
COMMENT ON TABLE hotel.passagens IS 'Cada passagem pela Porta da Neve, a única porta do hotel aberta no inverno. Numa nevasca, o hotel precisa saber quem está lá fora';
COMMENT ON COLUMN hotel.passagens.sentido IS 'saída (para fora, na neve) ou entrada (de volta para dentro)';
COMMENT ON TABLE hotel.salas IS 'As salas do hotel. As fechadas no inverno ficam trancadas, com o aquecedor desligado';
COMMENT ON COLUMN hotel.salas.situacao IS 'aberta ou fechada no inverno';
COMMENT ON TABLE hotel.temperaturas IS 'A temperatura de cada sala. O termostato só manda a temperatura quando ela muda meio grau, ou a cada 2 horas, se nada muda';
COMMENT ON COLUMN hotel.temperaturas.graus IS 'A temperatura da sala, em graus Celsius';
COMMENT ON TABLE hotel.neve IS 'O medidor de neve do pátio: a altura da neve no chão, medida a cada 10 minutos';
COMMENT ON COLUMN hotel.neve.altura_cm IS 'A altura da neve, em centímetros';
COMMENT ON TABLE hotel.aparelhos IS 'Os aparelhos cadastrados no Wi-Fi do hotel, com o dono de cada um';
COMMENT ON TABLE hotel.conexoes IS 'Cada vez que um aparelho se conectou ao Wi-Fi de uma sala. O Wi-Fi cobre todas as salas, até o Observatório, mas não chega lá fora, na neve';
COMMENT ON COLUMN hotel.conexoes.aparelho IS 'O código do aparelho (veja a tabela aparelhos)';

-- O jogador lê as tabelas do hotel, e mais nada do schema
GRANT USAGE ON SCHEMA hotel TO detetive_jogador;
GRANT SELECT ON hotel.pessoas, hotel.passagens, hotel.salas, hotel.temperaturas, hotel.neve, hotel.aparelhos,
                hotel.conexoes TO detetive_jogador;
