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

## Jogar no navegador

Com a aplicação rodando, abra <http://localhost:8080>. A tela é feita só com HTML, CSS e JavaScript, sem framework, e fica em `src/main/resources/static`.

1. **Abertura:** a história do caso e o seu nome de detetive.
2. **Investigação:** o HUD mostra as quatro fases, o tempo e quantas consultas você já fez. Na primeira vez, a janela "Como jogar" explica os quatro passos, que também aparecem numerados na tela:
   1. Leia a pista no dossiê. Ao lado dele ficam as tabelas do caso, com as colunas.
   2. Escreva o SQL no terminal e execute com o botão ou com `Ctrl + Enter`. Enquanto você digita, o terminal sugere comandos, tabelas e colunas: as setas escolhem, e `Enter` ou `Tab` completam. Tocar numa tabela ou coluna também coloca o nome no terminal. A **Colinha de SQL**, embaixo do terminal, mostra os comandos com exemplos e destaca o da fase atual; ela não soma tempo.
   3. Veja o resultado. Tocar numa célula anota o valor na resposta. Os erros mais comuns vêm com a correção, como "Você quis dizer FROM no lugar de FORM?" ou a lembrança de que texto vai entre aspas simples. Quando nada volta, a tela explica como conferir se o texto está escrito igual ao banco.
   4. Envie a resposta. Uma resposta no formato errado, como um nome onde a fase pede crachás, volta com a explicação do que a fase pede e não conta como erro.
3. **Dicas:** a lâmpada no canto de baixo, à direita, tem 4 dicas por fase, que abrem uma de cada vez, da mais leve até a resposta. O SQL de uma dica vai para o terminal com um toque.
4. **Caso encerrado:** depois da quarta fase aparecem, de cima para baixo:
   - de 1 a 3 estrelas, com o motivo de cada uma: uma por resolver o caso, uma por não abrir a dica que mostra a resposta e uma por não errar nenhuma resposta;
   - o placar da tentativa: o tempo, as consultas, as dicas e os erros, e o tempo no ranking;
   - o epílogo, com a solução do caso;
   - o ranking, com a sua posição, quanto falta para passar quem está logo na sua frente e as colocações em volta da sua;
   - os botões **Tentar de novo**, que começa uma nova tentativa da fase 1 com o relógio zerado, **Compartilhar**, que copia um texto com as estrelas, o tempo e a colocação (no celular, abre a janela de compartilhar), e **Voltar ao início**.
5. **Ranking:** o botão "Ver ranking", na abertura, mostra o ranking a qualquer hora, mesmo para quem ainda não jogou. A lista não tem limite: ela mostra 10 colocações por vez, e "Ver mais colocações" traz as próximas.

A investigação fica guardada no navegador. Se você fechar a página ou apertar Sair, dá para continuar depois de onde parou, mas o relógio do caso não para. Numa nova tentativa, o HUD mostra o número dela em cima do relógio. A tela tem modo claro e modo escuro: ela começa como o seu sistema e o botão com o sol ou a lua troca. Também funciona no celular.

## Testar a API

Com a aplicação rodando, dá para jogar pelo Postman, pelo Insomnia ou pelo terminal:

| Endpoint | O que envia | O que recebe |
|---|---|---|
| `POST /jogadores` | `{"nome": "Ana"}` | `{"token": "..."}` |
| `GET /fases/atual` | o token | a fase atual: número, título, conceito, pista e as tabelas liberadas, com as colunas. Também traz as `dicas` já abertas na fase, o `totalDeDicas` e a `investigacao`, o placar da tentativa atual: o nome do agente, o número da `tentativa`, o início, o tempo em `segundos`, as `consultas`, as `dicas` abertas, as `dicasDaResposta`, os `erros`, os `segundosNoRanking` e as `estrelas`. Depois da última fase, vem `terminou: true` e o `epilogo` |
| `POST /consultas` | o token e `{"sql": "..."}` | `{"colunas": [...], "linhas": [[...]], "cortado": false}` |
| `POST /respostas` | o token e `{"resposta": "..."}` | `{"acertou": true, "terminou": false}`. Uma resposta no formato errado (um nome onde a fase pede crachás, um crachá ou um nome sem sobrenome onde ela pede nomes, uma lista onde a resposta é uma só) volta com 400 e a explicação, e não é gravada |
| `POST /dicas` | o token e `{"numero": 1}` | `{"numero": 1, "texto": "...", "consulta": "SELECT ..."}`, uma dica da fase atual |
| `POST /tentativas` | o token, depois de resolver o caso | `{"numero": 2}`: começa uma nova tentativa, de novo na fase 1, com o relógio, as consultas, as dicas e os erros zerados |
| `GET /ranking` | nada; o token é opcional | 10 colocações, com a melhor tentativa de cada um (`posicao`, `nome`, `tentativa`, `segundos` no ranking, `segundosReais`, `consultas`, `dicas`, `dicasDaResposta`, `erros` e `estrelas`), o `total` de pessoas que resolveram o caso e as `regras` do tempo. `?depois-de=10` traz a página seguinte. Com o token de quem já terminou, vêm também `voce`, a colocação dessa pessoa, e `vizinhos`, as duas colocações antes e as duas depois da dela |

O token vai no cabeçalho `Authorization: Bearer SEU_TOKEN`. Os erros sempre vêm como `{"erro": "..."}`, com o status 400 (pedido inválido), 401 (sem token válido), 409 (caso já resolvido, ou uma nova tentativa pedida no meio da investigação) ou 503 (servidor ocupado).

Para jogar pelo terminal, cadastre um jogador e guarde o token que vier na resposta:

```bash
curl -X POST localhost:8080/jogadores -H 'Content-Type: application/json' -d '{"nome": "Ana"}'
```

Veja a pista da fase atual, trocando `SEU_TOKEN` pelo token recebido:

```bash
curl localhost:8080/fases/atual -H 'Authorization: Bearer SEU_TOKEN'
```

Investigue com SQL:

```bash
curl -X POST localhost:8080/consultas -H 'Authorization: Bearer SEU_TOKEN' -H 'Content-Type: application/json' -d '{"sql": "SELECT nome FROM pessoas ORDER BY nome LIMIT 2"}'
```

```json
{"colunas": ["nome"], "linhas": [["Adilson Ferraz"], ["Alice Bastos"]], "cortado": false}
```

E mande a resposta da fase:

```bash
curl -X POST localhost:8080/respostas -H 'Authorization: Bearer SEU_TOKEN' -H 'Content-Type: application/json' -d '{"resposta": "BZ-1234, BZ-5678"}'
```

As dicas abrem em ordem, de 1 a 4, sem pular: a 4 é a resposta da fase. Pedir de novo uma dica já aberta devolve a mesma dica, e cada dica aberta fica registrada no banco do sistema.

## Como o ranking funciona

Todo mundo que se cadastra fica guardado no banco do sistema, mas só entra no ranking quem resolveu o caso. Cada vez que a pessoa investiga o caso do começo ao fim é uma tentativa, e o ranking fica com a melhor tentativa de cada um: tentar de novo e fazer pior não muda nada. Fica na frente quem tem o menor tempo no ranking, que é o tempo real de investigação mais:

- 1 minuto por dica aberta (as dicas 1 a 3 de cada fase);
- 5 minutos pela dica 4 de uma fase, que mostra a resposta;
- 1 minuto por resposta errada (a que vem no formato errado não conta).

No empate, fica na frente quem executou menos consultas (cada vez que a pessoa clicou em Executar durante a investigação, com ou sem erro; as feitas depois de resolver o caso não contam), e depois quem terminou primeiro. Os valores ficam em `detetive.ranking`, no `application.yml`.

Cada tentativa ganha de 1 a 3 estrelas: uma por resolver o caso, uma se a pessoa não abriu a dica que mostra a resposta em nenhuma fase e uma se ela não errou nenhuma resposta. As dicas 1 a 3 não tiram estrela.

Cada consulta traz no máximo 200 linhas, e o campo `cortado` diz se havia mais. Consultas que passam de 5 segundos são interrompidas, e resultados com mais de 2 MB são recusados; os limites ficam em `detetive.consultas`, no `application.yml`. Toda consulta e toda resposta ficam registradas no banco do sistema, ligadas ao jogador.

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
| `detetive_sistema` | `detetive_sistema` | jogadores, tentativas, fases, dicas, respostas, progresso e consultas |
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

## Créditos

A tela usa duas fontes livres, com as licenças em `src/main/resources/static/fontes`:

- **Share Tech Mono**, de Carrois Type Design (Ralph du Carrois), sob a SIL Open Font License 1.1.
- **Special Elite**, de Brian J. Bonislawsky (Astigmatic), sob a Apache License 2.0.
