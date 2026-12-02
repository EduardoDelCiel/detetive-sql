-- Tabelas do caso 3, "O Fantasma do Museu". Cada caso tem o seu schema no
-- banco do caso: este usa o museu. O jogo põe o schema do caso aberto no
-- search_path, então o jogador escreve só SELECT * FROM lanternas.
-- A história e as regras dos dados estão em docs/planejamento/06-caso-3-o-fantasma-do-museu.md.

CREATE SCHEMA museu;

CREATE TABLE museu.pessoas (
    id     INTEGER      PRIMARY KEY,
    nome   VARCHAR(100) NOT NULL UNIQUE,
    papel  VARCHAR(20)  NOT NULL CHECK (papel IN ('público', 'copista', 'funcionário', 'imprensa'))
);

-- As análises das tintas: cada linha é uma amostra tirada de uma parte de um quadro
CREATE TABLE museu.amostras (
    id        INTEGER     GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    obra      VARCHAR(60) NOT NULL,
    data      DATE        NOT NULL,
    parte     VARCHAR(30) NOT NULL,
    pigmento  VARCHAR(30) NOT NULL
);

-- Na Noite das Lendas, cada visitante pega uma lanterna na entrada e devolve na saída
CREATE TABLE museu.lanternas (
    id         INTEGER   GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    lanterna   INTEGER   NOT NULL CHECK (lanterna BETWEEN 1 AND 60),
    pessoa_id  INTEGER   NOT NULL REFERENCES museu.pessoas (id),
    retirada   TIMESTAMP NOT NULL,
    devolucao  TIMESTAMP CHECK (devolucao > retirada)
);

CREATE TABLE museu.sensores (
    id         INTEGER     GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    sala       VARCHAR(30) NOT NULL CHECK (sala IN ('Hall', 'Salão de Baile', 'Sala dos Retratos', 'Biblioteca',
                                                    'Capela', 'Escadaria', 'Corredor', 'Sala Azul', 'Ateliê',
                                                    'Loja', 'Café')),
    data_hora  TIMESTAMP   NOT NULL
);

CREATE TABLE museu.rondas (
    id         INTEGER     GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    pessoa_id  INTEGER     NOT NULL REFERENCES museu.pessoas (id),
    sala       VARCHAR(30) NOT NULL CHECK (sala IN ('Hall', 'Salão de Baile', 'Sala dos Retratos', 'Biblioteca',
                                                    'Capela', 'Escadaria', 'Corredor', 'Sala Azul', 'Ateliê',
                                                    'Loja', 'Café')),
    inicio     TIMESTAMP   NOT NULL,
    fim        TIMESTAMP   NOT NULL,
    CHECK (fim > inicio)
);

CREATE TABLE museu.vendas (
    id          INTEGER     GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    pessoa_id   INTEGER     NOT NULL REFERENCES museu.pessoas (id),
    produto     VARCHAR(60) NOT NULL,
    quantidade  INTEGER     NOT NULL CHECK (quantidade > 0),
    data_hora   TIMESTAMP   NOT NULL
);

CREATE TABLE museu.copistas (
    id         INTEGER     GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    pessoa_id  INTEGER     NOT NULL REFERENCES museu.pessoas (id),
    obra       VARCHAR(60) NOT NULL,
    inicio     DATE        NOT NULL,
    fim        DATE        NOT NULL,
    CHECK (fim > inicio)
);

CREATE INDEX ON museu.lanternas (retirada);
CREATE INDEX ON museu.sensores (data_hora);
CREATE INDEX ON museu.rondas (sala, inicio);
CREATE INDEX ON museu.vendas (pessoa_id);

-- Descrições que o jogador vê ao explorar o banco
COMMENT ON TABLE museu.pessoas IS 'Todo mundo que aparece nos registros do museu e da Casa das Tintas';
COMMENT ON COLUMN museu.pessoas.papel IS 'público, copista, funcionário ou imprensa';
COMMENT ON TABLE museu.amostras IS 'As análises das tintas dos quadros: cada linha é uma amostra tirada de uma parte do quadro';
COMMENT ON COLUMN museu.amostras.data IS 'O dia em que a amostra foi analisada';
COMMENT ON COLUMN museu.amostras.pigmento IS 'O pó colorido que dá a cor à tinta';
COMMENT ON TABLE museu.lanternas IS 'As lanternas da Noite das Lendas, nos sábados de novembro: quem pegou cada uma e quando devolveu';
COMMENT ON COLUMN museu.lanternas.lanterna IS 'O número da lanterna, de 1 a 60';
COMMENT ON COLUMN museu.lanternas.devolucao IS 'Quando a pessoa devolveu a lanterna. Vazio (NULL): não devolveu';
COMMENT ON TABLE museu.sensores IS 'Cada vez que o sensor de uma sala percebeu alguém se mexendo. Ficam ligados de noite, das 22h30 às 6h58';
COMMENT ON COLUMN museu.sensores.sala IS 'O sensor só percebe quem se mexe: quem fica parado não aparece';
COMMENT ON TABLE museu.rondas IS 'A ronda do vigia: cada sala que ele conferiu, de que horas até que horas. Uma ronda por hora, das 23h às 6h';
COMMENT ON TABLE museu.vendas IS 'As vendas de novembro da Casa das Tintas, a loja de material de pintura em frente ao museu';
COMMENT ON TABLE museu.copistas IS 'O cadastro de copistas: quem pode pintar uma cópia de uma obra, na frente dela, de que dia até que dia';
COMMENT ON COLUMN museu.copistas.obra IS 'A obra copiada. As telas dos copistas ficam guardadas no Ateliê';

-- O jogador lê as tabelas do museu, e mais nada do schema
GRANT USAGE ON SCHEMA museu TO detetive_jogador;
GRANT SELECT ON museu.pessoas, museu.amostras, museu.lanternas, museu.sensores, museu.rondas,
                museu.vendas, museu.copistas TO detetive_jogador;
