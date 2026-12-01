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

## Testar a API

Com a aplicação rodando, dá para testar pelo Postman, pelo Insomnia ou pelo terminal. Primeiro, cadastre um jogador. A resposta traz o token dele:

```bash
curl -X POST localhost:8080/jogadores -H 'Content-Type: application/json' -d '{"nome": "Ana"}'
```

Os outros endpoints pedem esse token no cabeçalho `Authorization: Bearer`. O `POST /consultas` executa um SQL no banco do caso com o usuário somente leitura. Troque `SEU_TOKEN` pelo token recebido:

```bash
curl -X POST localhost:8080/consultas -H 'Authorization: Bearer SEU_TOKEN' -H 'Content-Type: application/json' -d '{"sql": "SELECT nome FROM pessoas ORDER BY nome LIMIT 2"}'
```

A resposta traz as colunas, as linhas e se o resultado foi cortado:

```json
{"colunas": ["nome"], "linhas": [["Adilson Ferraz"], ["Alice Bastos"]], "cortado": false}
```

Cada resposta traz no máximo 200 linhas, e o campo `cortado` diz se havia mais. Consultas que passam de 5 segundos são interrompidas, e resultados com mais de 2 MB são recusados. Os limites ficam em `detetive.consultas`, no `application.yml`. Se o SQL não puder rodar, a resposta vem com o status 400 e o motivo no campo `erro`.

## Como o SQL do jogador é protegido

O jogador digita SQL de verdade, e bloquear palavras como `DELETE` não basta. Por isso, a proteção tem várias camadas:

1. **Validador:** antes de ir ao banco, o `ValidadorDeSql` aceita um comando por vez, e só de leitura (`SELECT`, `WITH`, `TABLE` ou `VALUES`). Ele existe para dar uma mensagem clara; as camadas seguintes são as que garantem a segurança.
2. **Usuário do banco:** o SQL roda com o `detetive_jogador`. Ele só lê as quatro tabelas do caso, toda transação dele é somente leitura, e ele não vê o banco do sistema nem a consulta de outros jogadores.
3. **Transação desfeita:** cada consulta roda numa transação que sempre termina em `rollback`. Antes de a conexão voltar ao pool, as travas de sessão também são soltas.
4. **Tempo:** cada consulta tem 5 segundos, controlados pelo banco (`statement_timeout`) e pelo Java (`setQueryTimeout`).
5. **Tamanho:** cada resultado tem no máximo 200 linhas (`setMaxRows`) e 2 MB.
6. **Recursos do banco:** o usuário do jogador tem no máximo 10 conexões e 50 MB de arquivos temporários.

Os testes de `AtaquesTests` tentam furar essas camadas: escrever no banco, travar o servidor, puxar dados demais e atrapalhar outros jogadores.

## Os dois bancos

Um único PostgreSQL guarda os dois bancos do jogo, cada um com o seu usuário:

| Banco | Usuário | O que guarda |
|---|---|---|
| `detetive_sistema` | `detetive_sistema` | jogadores, fases, respostas, progresso e consultas |
| `detetive_caso` | `detetive_caso` | pessoas, acessos, depoimentos e compras |

Um usuário não consegue se conectar ao banco do outro. Para abrir os bancos no DBeaver, use `localhost`, a porta do `.env` (5432, se você não mudou) e o usuário e a senha de cada banco.

No banco do caso existe ainda o usuário `detetive_jogador`. É com ele que o SQL do jogador roda, e ele só consegue ler as quatro tabelas do caso: não altera nada, não vê o banco do sistema e não interfere nas consultas de outros jogadores.

## O banco do caso

Na subida, o Flyway cria as tabelas e carrega os dados do caso a partir dos arquivos de `src/main/resources/db/caso`. Os dados de pessoas, acessos, compras e depoimentos vêm do programa `ferramentas/GeradorDosDadosDoCaso.java`. Ele mistura os registros da história com distrações sorteadas, que saem sempre iguais.

Para mudar os dados, altere o gerador e rode, na raiz do projeto:

```bash
java ferramentas/GeradorDosDadosDoCaso.java
```

Depois, apague e recrie o banco com os dois comandos do fim desta página, porque o Flyway não roda de novo um arquivo que já rodou. O teste `ResolucaoDoCasoTests` resolve o caso inteiro com SQL e confere que cada fase continua com uma única resposta.

## Recriar o banco do zero

Os bancos, os usuários e as senhas são criados só na primeira vez que o PostgreSQL sobe. Se você trocar uma senha no `.env`, mudar os dados do caso ou estiver com um banco criado antes do usuário `detetive_jogador` existir, apague os dados e suba de novo:

```bash
docker compose down -v
```

```bash
docker compose up -d
```
