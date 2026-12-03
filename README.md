# Detetive SQL

Jogo no navegador em que você descobre o culpado de um crime escrevendo consultas SQL de verdade.

São cinco casos, de quatro fases cada, que abrem um depois do outro num mapa: 1. O sumiço do troféu, 2. Cadê o Pipoca?, 3. O Fantasma do Museu, 4. Morte no Expresso Aurora e 5. Nevasca no Hotel Pico Gelado. A cada caso, o SQL fica mais difícil: o primeiro começa no `WHERE`, e o último termina com `WITH` e funções como `ROW_NUMBER` e `LAG`. O planejamento dos casos está em [docs/planejamento](docs/planejamento/README.md), e ele conta a solução do jogo.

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

1. **Conta:** na abertura, você cria uma conta com um nome de detetive e uma senha de pelo menos 6 caracteres, ou entra numa conta que já tem. A mesma conta funciona em qualquer aparelho, e sair num aparelho não desconecta os outros.
2. **Mapa dos casos:** depois de entrar, você chega ao mapa. Cada caso tem o seu cenário (o prédio do Bug Zero, o parque, o museu, a estação de trem e o hotel na neve), e um caminho liga as fases em ordem: calçada, estradinha de terra, pedras no gramado, trilhos e pegadas na neve. Como num mapa de videogame, um caso só abre depois que o anterior foi resolvido; até lá, ele fica coberto pela neblina. Clicar numa placa ou numa fase mostra o caso no painel ao lado: a situação, as estrelas, o melhor tempo e as quatro fases. Ao resolver uma fase, a tela volta ao mapa, o caminho até a próxima fase se desenha e o detetive anda até ela. O relógio de um caso começa quando você abre o caso.
3. **Investigação:** o HUD mostra o caso, as quatro fases, o tempo e quantas consultas você já fez, e o botão Mapa volta ao mapa (o relógio do caso continua correndo). Na primeira vez, a janela "Como jogar" explica os quatro passos, que também aparecem numerados na tela:
   1. Leia a pista no dossiê. Ao lado dele ficam as tabelas do caso, com as colunas.
   2. Escreva o SQL no terminal e execute com o botão ou com `Ctrl + Enter`. Enquanto você digita, o terminal sugere comandos, tabelas e colunas: as setas escolhem, e `Enter` ou `Tab` completam. Tocar numa tabela ou coluna também coloca o nome no terminal. A **Colinha de SQL**, embaixo do terminal, mostra os comandos com exemplos e destaca o da fase atual; ela não soma tempo.
   3. Veja o resultado. Tocar numa célula anota o valor na resposta. Os erros mais comuns vêm com a correção, como "Você quis dizer FROM no lugar de FORM?" ou a lembrança de que texto vai entre aspas simples. Quando nada volta, a tela explica como conferir se o texto está escrito igual ao banco, ou, se a consulta usou `= NULL`, que o vazio se procura com `IS NULL`. Num `NOT IN` com uma consulta dentro, ela avisa que um `NULL` na lista faz o `NOT IN` não achar ninguém, e sugere o `NOT EXISTS`. Um `COUNT` ou um `MAX` no `WHERE` volta com a explicação de que o `WHERE` olha uma linha por vez e de que os grupos se filtram no `HAVING`. Nas funções com `OVER`, como `ROW_NUMBER` e `LAG`, a tela explica que elas não podem ficar no `WHERE` e vão num `WITH`, que o `WHERE` não enxerga um apelido criado com `AS` no `SELECT` e que o `LAG` precisa do `OVER`. Um `INTERVAL 30 minutes` sem aspas volta com a forma certa: `INTERVAL '30 minutes'`.
   4. Envie a resposta. Uma resposta no formato errado, como um nome onde a fase pede crachás, volta com a explicação do que a fase pede e não conta como erro.
4. **Dicas:** a lâmpada no canto de baixo, à direita, tem 4 dicas por fase, que abrem uma de cada vez, da mais leve até a resposta. O SQL de uma dica vai para o terminal com um toque.
5. **Caso encerrado:** depois da quarta fase aparecem, de cima para baixo:
   - de 1 a 3 estrelas, com o motivo de cada uma: uma por resolver o caso, uma por não abrir a dica que mostra a resposta e uma por não errar nenhuma resposta;
   - o placar da tentativa: o tempo, as consultas, as dicas e os erros, e o tempo no ranking;
   - o epílogo, com a solução do caso;
   - o ranking do caso, com a sua posição, quanto falta para passar quem está logo na sua frente e as colocações em volta da sua;
   - os botões **Tentar de novo**, que começa uma nova tentativa do caso, da fase 1 e com o relógio zerado, **Ir para o mapa**, onde o caminho até o próximo caso se abre, e **Compartilhar**, que copia um texto com as estrelas, o tempo e a colocação (no celular, abre a janela de compartilhar).
6. **Treinar uma fase:** no painel do mapa, cada fase já resolvida tem o botão Treinar, que joga de novo só aquela fase. O treino não conta no ranking nem muda o seu tempo.
7. **Ranking:** o botão Ranking, no mapa, mostra o ranking geral e o de cada caso, em abas. A abertura também tem o botão, para quem ainda nem jogou. A lista não tem limite: ela mostra 10 colocações por vez, e "Ver mais colocações" traz as próximas.

A conta fica guardada no navegador: se você fechar a página, o botão "Abrir o mapa dos casos" leva de volta ao mapa, de onde você parou, mas o relógio de um caso aberto não para. Numa nova tentativa, o HUD mostra o número dela em cima do relógio. A tela tem modo claro e modo escuro: ela começa como o seu sistema e o botão com o sol ou a lua troca. No modo claro o mapa é de dia, e no escuro, de noite. Também funciona no celular, onde o mapa rola de lado.

## Publicar na internet

O jogo pode ficar num link que qualquer pessoa abre no navegador, sem baixar o projeto. A publicação é de graça: o site fica no [Render](https://render.com) e o banco no [Neon](https://neon.com). O passo a passo, feito todo pelo navegador, está em [docs/PUBLICAR.md](docs/PUBLICAR.md).

O Render monta o jogo a partir de dois arquivos da raiz do projeto: o `render.yaml`, que descreve o serviço e as variáveis, e o `Dockerfile`, a receita da imagem do jogo. Na primeira subida, com o endereço do Neon na variável `DATABASE_URL`, o jogo cria sozinho os seus bancos e os seus usuários (classe `BancoNaNuvem`). No computador, nada muda: sem `DATABASE_URL`, o jogo usa o Docker Compose e o `.env`, como antes.

## Testar a API

Com a aplicação rodando, dá para jogar pelo Postman, pelo Insomnia ou pelo terminal:

| Endpoint | O que envia | O que recebe |
|---|---|---|
| `POST /jogadores` | `{"nome": "Ana", "senha": "segredo123"}` | `{"token": "..."}`: a conta é criada já conectada. O nome tem de 1 a 30 caracteres, e a senha, pelo menos 6. Um nome que já tem dono volta com 409 |
| `POST /sessoes` | `{"nome": "Ana", "senha": "segredo123"}` | `{"token": "...", "nome": "Ana"}`: entra na conta, em outro aparelho. Depois de 5 senhas erradas em 10 minutos para o mesmo nome, as próximas voltam com 429 até a espera passar |
| `DELETE /sessoes` | o token | 204: sai da conta só neste aparelho |
| `GET /casos` | nada | os casos, com o número, o título e o lugar |
| `GET /mapa` | o token | o `agente`, o `casoAtual` (o caso aberto) e, para cada caso, se ele está `liberado`, `resolvido` ou `emAndamento`, as `estrelas` e os `segundos` da melhor tentativa, a `historia` (só nos casos liberados) e as quatro fases, cada uma `concluida`, `atual` ou não |
| `POST /casos/{caso}/abrir` | o token | `{"caso": 1, "treino": false}`: abre o caso para investigar, e as chamadas abaixo passam a valer para ele. Se ele já foi resolvido, abre o resultado. Um caso trancado volta com 409 |
| `POST /casos/{caso}/fases/{ordem}/treino` | o token | `{"caso": 1, "treino": true}`: joga de novo uma fase já resolvida. O treino termina quando a fase é resolvida e não entra no ranking |
| `GET /fases/atual` | o token | a fase atual do caso aberto: número, título, conceito, pista e as tabelas liberadas, com as colunas. Também traz o `caso`, a `trilha` das quatro fases, as `dicas` já abertas na fase, o `totalDeDicas` e a `investigacao`, o placar da tentativa atual: o nome do agente, o número da `tentativa`, se é `treino`, o início, o tempo em `segundos`, as `consultas`, as `dicas` abertas, as `dicasDaResposta`, os `erros`, os `segundosNoRanking` e as `estrelas`. Depois da última fase, vem `terminou: true` e o `epilogo` |
| `POST /consultas` | o token e `{"sql": "..."}` | `{"colunas": [...], "linhas": [[...]], "cortado": false}` |
| `POST /respostas` | o token e `{"resposta": "..."}` | `{"acertou": true, "terminou": false}`. Uma resposta no formato errado (um nome onde a fase pede crachás, um crachá ou um nome sem sobrenome onde ela pede nomes, uma lista onde a resposta é uma só) volta com 400 e a explicação, e não é gravada. Opcionais, `"caso"` e `"fase"` dizem de qual fase é a resposta (o `caso` e o `numero` de `GET /fases/atual`): se a fase já mudou, por exemplo em outra aba, a resposta volta com 409 e não é conferida |
| `POST /dicas` | o token e `{"numero": 1}` | `{"numero": 1, "texto": "...", "consulta": "SELECT ..."}`, uma dica da fase atual. `"caso"` e `"fase"`, opcionais, valem como nas respostas: a dica de uma fase que não é mais a atual volta com 409 e não abre |
| `POST /tentativas` | o token, depois de resolver o caso aberto | `{"numero": 2}`: começa uma nova tentativa do caso, de novo na fase 1, com o relógio, as consultas, as dicas e os erros zerados |
| `GET /ranking?caso=1` | nada; o token é opcional | o ranking de um caso: 10 colocações, com a melhor tentativa de cada um (`posicao`, `nome`, `tentativa`, `segundos` no ranking, `segundosReais`, `consultas`, `dicas`, `dicasDaResposta`, `erros` e `estrelas`), o `total` de pessoas que resolveram o caso e as `regras` do tempo. `&depois-de=10` traz a página seguinte. Com o token de quem já resolveu, vêm também `voce`, a colocação dessa pessoa, e `vizinhos`, as duas colocações antes e as duas depois da dela |
| `GET /ranking/geral` | nada; o token é opcional | o ranking de todos os casos juntos (`posicao`, `nome`, `casos` resolvidos, a soma dos `segundos` e das `estrelas`), com a mesma paginação, `voce` e `vizinhos` |

O token vai no cabeçalho `Authorization: Bearer SEU_TOKEN`. Os erros sempre vêm como `{"erro": "..."}`, com o status 400 (pedido inválido), 401 (sem token válido, ou nome e senha que não batem), 404 (caso ou fase que não existe), 409 (caso trancado ou já resolvido, nome que já tem dono, treino de uma fase que você ainda não resolveu, uma nova tentativa pedida no meio da investigação, ou uma resposta ou dica de uma fase que não é mais a atual), 429 (senhas erradas demais) ou 503 (servidor ocupado).

Para jogar pelo terminal, crie uma conta e guarde o token que vier na resposta:

```bash
curl -X POST localhost:8080/jogadores -H 'Content-Type: application/json' -d '{"nome": "Ana", "senha": "segredo123"}'
```

Abra o primeiro caso, trocando `SEU_TOKEN` pelo token recebido:

```bash
curl -X POST localhost:8080/casos/1/abrir -H 'Authorization: Bearer SEU_TOKEN'
```

Veja a pista da fase atual:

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

Cada caso tem o seu ranking. Todo mundo que cria uma conta fica guardado no banco do sistema, mas só entra no ranking de um caso quem resolveu aquele caso. Cada vez que a pessoa investiga o caso do começo ao fim é uma tentativa, e o ranking fica com a melhor tentativa de cada um: tentar de novo e fazer pior não muda nada, e o treino de uma fase não conta. Fica na frente quem tem o menor tempo no ranking, que é o tempo real de investigação mais:

- 1 minuto por dica aberta (as dicas 1 a 3 de cada fase);
- 5 minutos pela dica 4 de uma fase, que mostra a resposta;
- 1 minuto por resposta errada (a que vem no formato errado não conta).

No empate, fica na frente quem executou menos consultas (cada vez que a pessoa clicou em Executar durante a investigação, com ou sem erro; as feitas depois de resolver o caso não contam), e depois quem terminou primeiro. Os valores ficam em `detetive.ranking`, no `application.yml`.

O ranking geral junta os casos: fica na frente quem resolveu mais casos e, no empate, quem tem a menor soma dos tempos no ranking, com a melhor tentativa de cada caso.

Cada tentativa ganha de 1 a 3 estrelas: uma por resolver o caso, uma se a pessoa não abriu a dica que mostra a resposta em nenhuma fase e uma se ela não errou nenhuma resposta. As dicas 1 a 3 não tiram estrela.

Cada consulta traz no máximo 200 linhas, e o campo `cortado` diz se havia mais. Consultas que passam de 5 segundos são interrompidas, e resultados com mais de 2 MB são recusados; os limites ficam em `detetive.consultas`, no `application.yml`. Toda consulta e toda resposta ficam registradas no banco do sistema, ligadas ao jogador.

## Como o SQL do jogador é protegido

O jogador digita SQL de verdade, e bloquear palavras como `DELETE` não basta. Por isso, a proteção tem várias camadas:

1. **Validador:** antes de ir ao banco, o `ValidadorDeSql` aceita um comando por vez, e só de leitura (`SELECT`, `WITH`, `TABLE` ou `VALUES`). Ele existe para dar uma mensagem clara; as camadas seguintes são as que garantem a segurança.
2. **Usuário do banco:** o SQL roda com o `detetive_jogador`. Ele só lê as tabelas dos casos, toda transação dele é somente leitura, e ele não vê o banco do sistema nem a consulta de outros jogadores. Na internet, onde o banco não tem superusuário, cada conexão entra com um usuário só dela, de `detetive_jogador_1` a `detetive_jogador_8`, com as mesmas permissões (veja [docs/PUBLICAR.md](docs/PUBLICAR.md)).
3. **Transação desfeita:** cada consulta roda numa transação que sempre termina em `rollback`. Antes de a conexão voltar ao pool, as travas de sessão também são soltas.
4. **Tempo:** cada consulta tem 5 segundos, controlados pelo banco (`statement_timeout`) e pelo Java (`setQueryTimeout`).
5. **Tamanho:** cada resultado tem no máximo 200 linhas (`setMaxRows`) e 2 MB.
6. **Recursos do banco:** no computador, o usuário do jogador tem no máximo 10 conexões e 50 MB de arquivos temporários. Na internet, cada usuário do jogador tem no máximo 2 conexões, e o limite de arquivos temporários, que precisa de superusuário, fica de fora: lá, quem segura as consultas pesadas são os 5 segundos.

Os testes de `AtaquesTests` tentam furar essas camadas: escrever no banco, travar o servidor, puxar dados demais e atrapalhar outros jogadores.

## Os dois bancos

Um único PostgreSQL guarda os dois bancos do jogo, cada um com o seu usuário:

| Banco | Usuário | O que guarda |
|---|---|---|
| `detetive_sistema` | `detetive_sistema` | casos, fases, dicas, contas, sessões, tentativas, respostas, progresso e consultas |
| `detetive_caso` | `detetive_caso` | as tabelas dos casos, cada caso no seu schema |

Um usuário não consegue se conectar ao banco do outro. Para abrir os bancos no DBeaver, use `localhost`, a porta do `.env` (5432, se você não mudou) e o usuário e a senha de cada banco.

No banco do caso existe ainda o usuário `detetive_jogador`. É com ele que o SQL do jogador roda, e ele só consegue ler as tabelas dos casos: não altera nada, não vê o banco do sistema e não interfere nas consultas de outros jogadores.

Junto com ele existem os usuários `detetive_jogador_1` a `detetive_jogador_8`, que herdam as mesmas permissões. Com a variável `JOGADOR_DB_USUARIOS` acima de 1, como na internet, cada conexão do SQL do jogador entra com um deles. No computador, o padrão é 1, e tudo roda com o `detetive_jogador`. Num banco criado antes desses usuários existirem, eles só aparecem depois de recriar o banco do zero.

## O banco do caso

Na subida, o Flyway cria as tabelas e carrega os dados dos casos a partir dos arquivos de `src/main/resources/db/caso`. Cada caso fica no seu schema: o caso 1 no `public`, o caso 2 no `parque`, o caso 3 no `museu`, o caso 4 no `trem` e o caso 5 no `hotel`. Quando o jogador abre um caso, o jogo põe o schema dele no `search_path`, então o jogador escreve só `FROM pessoas`.

Os dados vêm de um gerador por caso, que mistura os registros da história com distrações sorteadas, que saem sempre iguais:

| Caso | Gerador | Teste que resolve o caso com SQL |
|---|---|---|
| 1. O sumiço do troféu | `ferramentas/GeradorDosDadosDoCaso.java` | `ResolucaoDoCasoTests` |
| 2. Cadê o Pipoca? | `ferramentas/GeradorDoCasoDoParque.java` | `ResolucaoDoCasoDoParqueTests` |
| 3. O Fantasma do Museu | `ferramentas/GeradorDoCasoDoMuseu.java` | `ResolucaoDoCasoDoMuseuTests` |
| 4. Morte no Expresso Aurora | `ferramentas/GeradorDoCasoDoTrem.java` | `ResolucaoDoCasoDoTremTests` |
| 5. Nevasca no Hotel Pico Gelado | `ferramentas/GeradorDoCasoDoHotel.java` | `ResolucaoDoCasoDoHotelTests` |

Para mudar os dados, altere o gerador e rode, na raiz do projeto:

```bash
java ferramentas/GeradorDosDadosDoCaso.java
```

Depois, apague e recrie o banco com os dois comandos do fim desta página, porque o Flyway não roda de novo um arquivo que já rodou. Os testes de resolução resolvem cada caso inteiro com SQL e conferem que cada fase continua com uma única resposta e que cada armadilha continua levando à resposta errada.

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
