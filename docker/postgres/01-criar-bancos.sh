#!/bin/bash
# Cria os dois bancos do jogo, cada um com o seu próprio usuário, e o usuário
# do jogador, que só lê as tabelas do caso.
# O PostgreSQL só roda este script na primeira subida, com o volume vazio.
# Para recriar tudo do zero: docker compose down -v && docker compose up -d
set -eo pipefail

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres \
     -v sistema_senha="$SISTEMA_DB_PASSWORD" \
     -v caso_senha="$CASO_DB_PASSWORD" \
     -v jogador_senha="$JOGADOR_DB_PASSWORD" <<'SQL'
-- Banco do sistema: jogadores, fases, respostas, progresso e consultas.
CREATE ROLE detetive_sistema LOGIN PASSWORD :'sistema_senha';
CREATE DATABASE detetive_sistema OWNER detetive_sistema;

-- Banco do caso: pessoas, acessos, depoimentos e compras.
CREATE ROLE detetive_caso LOGIN PASSWORD :'caso_senha';
CREATE DATABASE detetive_caso OWNER detetive_caso;

-- Por padrão, qualquer usuário pode se conectar a qualquer banco.
-- Aqui, cada banco só aceita o próprio dono e quem receber permissão depois.
REVOKE ALL ON DATABASE detetive_sistema FROM PUBLIC;
REVOKE ALL ON DATABASE detetive_caso FROM PUBLIC;

-- Usuário que roda o SQL do jogador. Só entra no banco do caso, e a migração
-- V6 dá a ele leitura nas quatro tabelas do caso, e em mais nada.
CREATE ROLE detetive_jogador LOGIN PASSWORD :'jogador_senha';
GRANT CONNECT ON DATABASE detetive_caso TO detetive_jogador;
ALTER ROLE detetive_jogador CONNECTION LIMIT 10;

-- Os usuários de uma conexão só, de detetive_jogador_1 a detetive_jogador_8,
-- para quando a aplicação usa detetive.jogador.usuarios maior que 1
-- (application.yml): cada conexão entra com um deles. São membros de
-- detetive_jogador, de quem herdam a entrada no banco do caso e a leitura das
-- tabelas, e têm a mesma senha.
SELECT format('CREATE ROLE %I LOGIN PASSWORD %L IN ROLE detetive_jogador CONNECTION LIMIT 2',
              'detetive_jogador_' || numero, :'jogador_senha')
FROM generate_series(1, 8) AS numero
\gexec

-- As regras de cada usuário do jogador. A configuração de um usuário não passa
-- para os membros dele, por isso cada um recebe as suas.
DO $$
DECLARE
    usuario text;
BEGIN
    FOR usuario IN SELECT rolname FROM pg_roles WHERE rolname ~ '^detetive_jogador(_[0-9]+)?$' LOOP
        -- Mesmo que alguma permissão escape, toda transação dele é somente leitura
        EXECUTE format('ALTER ROLE %I SET default_transaction_read_only = on', usuario);
        -- Os jogadores dividem os usuários: um não pode ver a consulta do outro
        EXECUTE format('ALTER ROLE %I SET track_activities = off', usuario);
        -- Mensagens de erro sempre em inglês, que a aplicação traduz para o jogador
        EXECUTE format('ALTER ROLE %I SET lc_messages = %L', usuario, 'C');
        -- Limites no próprio banco, além dos que a aplicação já põe
        EXECUTE format('ALTER ROLE %I SET statement_timeout = %L', usuario, '5s');
        EXECUTE format('ALTER ROLE %I SET idle_in_transaction_session_timeout = %L', usuario, '10s');
        EXECUTE format('ALTER ROLE %I SET temp_file_limit = %L', usuario, '50MB');
    END LOOP;
END
$$;

-- Nem derrubar a conexão de outro jogador
\connect detetive_caso
REVOKE EXECUTE ON FUNCTION pg_terminate_backend(integer, bigint), pg_cancel_backend(integer) FROM PUBLIC;
SQL
