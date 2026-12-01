#!/bin/bash
# Cria os dois bancos do jogo, cada um com o seu próprio usuário.
# O PostgreSQL só roda este script na primeira subida, com o volume vazio.
# Para recriar tudo do zero: docker compose down -v && docker compose up -d
set -eo pipefail

psql -v ON_ERROR_STOP=1 --username "$POSTGRES_USER" --dbname postgres \
     -v sistema_senha="$SISTEMA_DB_PASSWORD" \
     -v caso_senha="$CASO_DB_PASSWORD" <<'SQL'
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
SQL
