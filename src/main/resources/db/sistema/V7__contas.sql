-- Contas: quem cria a conta com senha entra de qualquer aparelho e continua de
-- onde parou, com o mesmo perfil.

-- A senha fica guardada com BCrypt, que não dá para desfazer. Fica vazia para
-- quem jogou antes das contas: essas pessoas continuam só no aparelho em que
-- começaram.
ALTER TABLE jogadores ADD COLUMN senha_hash VARCHAR(100);

-- O nome de detetive é o login: cada conta tem um nome só dela, sem diferença
-- entre maiúsculas e minúsculas
CREATE UNIQUE INDEX nome_de_conta_unico ON jogadores (lower(nome)) WHERE senha_hash IS NOT NULL;

-- Cada aparelho em que a pessoa entra tem a sua sessão, com o próprio token. O
-- banco guarda só o hash do token. Sair desconecta só aquele aparelho.
CREATE TABLE sessoes (
    token_hash  CHAR(64)    PRIMARY KEY,
    jogador_id  BIGINT      NOT NULL REFERENCES jogadores (id),
    criada_em   TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX ON sessoes (jogador_id);

-- O token de quem já jogava continua valendo
INSERT INTO sessoes (token_hash, jogador_id, criada_em)
SELECT token_hash, id, cadastrado_em FROM jogadores;
