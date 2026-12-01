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
-- Mesmo que alguma permissão escape, toda transação dele é somente leitura
ALTER ROLE detetive_jogador SET default_transaction_read_only = on;
-- Todos os jogadores usam este usuário: um não pode ver a consulta do outro
ALTER ROLE detetive_jogador SET track_activities = off;
-- Mensagens de erro sempre em inglês, que a aplicação traduz para o jogador
ALTER ROLE detetive_jogador SET lc_messages = 'C';
-- Limites no próprio banco, além dos que a aplicação já põe
ALTER ROLE detetive_jogador CONNECTION LIMIT 10;
ALTER ROLE detetive_jogador SET statement_timeout = '5s';
ALTER ROLE detetive_jogador SET idle_in_transaction_session_timeout = '10s';
ALTER ROLE detetive_jogador SET temp_file_limit = '50MB';

-- Nem derrubar a conexão de outro jogador
\connect detetive_caso
REVOKE EXECUTE ON FUNCTION pg_terminate_backend(integer, bigint), pg_cancel_backend(integer) FROM PUBLIC;
SQL
