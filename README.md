# Detetive SQL

Jogo no navegador em que você descobre o culpado de um crime escrevendo consultas SQL de verdade.

O projeto está em construção. O planejamento do primeiro caso está em [docs/planejamento](docs/planejamento/README.md), e ele conta a solução do jogo.

## Como rodar em desenvolvimento

Você precisa do Java 21 e do Docker. Não precisa instalar o Maven: o projeto traz o `mvnw`.

1. Crie o arquivo `.env` a partir do modelo e troque as senhas:

   ```bash
   cp .env.example .env
   ```

2. Suba o PostgreSQL com os dois bancos:

   ```bash
   docker compose up -d
   ```

3. Rode a aplicação:

   ```bash
   ./mvnw spring-boot:run
   ```

   No Windows, use `mvnw.cmd spring-boot:run`. No IntelliJ, dá para rodar direto pela classe `DetetiveSqlApplication`. Na subida, o log mostra uma linha para cada banco conectado.

Para rodar os testes, com o Docker ligado:

```bash
./mvnw test
```

## Os dois bancos

Um único PostgreSQL guarda os dois bancos do jogo, cada um com o seu usuário:

| Banco | Usuário | O que guarda |
|---|---|---|
| `detetive_sistema` | `detetive_sistema` | jogadores, fases, respostas, progresso e consultas |
| `detetive_caso` | `detetive_caso` | pessoas, acessos, depoimentos e compras |

Um usuário não consegue se conectar ao banco do outro. Para abrir os bancos no DBeaver, use `localhost`, a porta do `.env` (5432, se você não mudou) e o usuário e a senha de cada banco.

Os bancos e as senhas são criados só na primeira vez que o PostgreSQL sobe. Se você trocar uma senha no `.env` depois disso, apague os dados e suba de novo:

```bash
docker compose down -v
```

```bash
docker compose up -d
```
