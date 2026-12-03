-- O usuário do jogador, criado em docker/postgres/01-criar-bancos.sh, só lê as
-- quatro tabelas do caso. Ele não vê o histórico do Flyway nem nada mais.
GRANT SELECT ON pessoas, acessos, depoimentos, compras TO detetive_jogador;
