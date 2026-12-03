# Publicar o jogo na internet

No fim deste passo a passo, o jogo fica num link como `https://detetive-sql.onrender.com`. Qualquer pessoa abre esse link no navegador, no computador ou no celular, sem instalar nada e sem baixar o projeto do GitHub.

São dois serviços, os dois com plano grátis:

| Serviço | O que faz |
|---|---|
| [Neon](https://neon.com) | guarda o banco de dados (PostgreSQL): contas, progresso, ranking e as tabelas dos casos |
| [Render](https://render.com) | roda o jogo e dá o link |

Tudo é feito pelo navegador e leva uns 20 minutos. Não precisa instalar nada no computador: o que o Render usa já está no repositório, na branch `main`.

> **Um segredo:** o endereço do banco que o Neon mostra (o `DATABASE_URL`) traz a senha do banco. Ele vai só para o Render. Não coloque esse endereço no GitHub nem mande por mensagem.

## Parte 1: o banco no Neon

1. Abra <https://neon.com>, clique em **Sign up** e entre com a sua conta do GitHub.
2. Crie um projeto. Na primeira vez, o Neon já abre essa tela; depois, é o botão **New project**. Preencha assim:
   - **Project name:** `detetive-sql`
   - **Postgres version:** deixe a que já vem marcada. O jogo precisa da 15 ou de uma mais nova.
   - **Cloud service provider:** AWS
   - **Region:** **AWS US East 1 (N. Virginia)**. O jogo vai ficar no Render, também na Virgínia, e conversa com o banco várias vezes a cada clique. Com os dois perto, o jogo fica rápido.

   Deixe as outras opções como estão e clique em **Create project**.
3. No painel do projeto, clique em **Connect**. Aparece o endereço do banco, parecido com este:

   ```
   postgresql://neondb_owner:npg_AbCd1234EfGh@ep-nome-123456-pooler.us-east-1.aws.neon.tech/neondb?sslmode=require&channel_binding=require
   ```

   Se a senha aparecer como asteriscos (`****`), clique no botão que mostra a senha. Depois copie o endereço inteiro e guarde num lugar seguro até a Parte 2.

   Tanto faz se a opção **Connection pooling** estiver ligada ou desligada. O jogo usa sempre a conexão direta, porque precisa dela para separar um jogador do outro.
4. **Não crie usuários nem bancos no painel do Neon.** Na primeira vez que sobe, o próprio jogo cria os bancos `detetive_sistema` e `detetive_caso` e os usuários de que precisa. Os usuários criados pelo painel ganham poderes de administrador, e o jogo se recusa a usá-los para rodar o SQL dos jogadores.

## Parte 2: o jogo no Render

1. Abra <https://render.com>, clique em **Get Started** e entre com a sua conta do GitHub.

   O Render diz que o plano grátis não precisa de cartão de crédito. Às vezes, porém, ele pede um cartão só para confirmar a conta, contra fraudes. Mesmo nesse caso, o serviço do jogo fica no plano **Free**, que não é cobrado.
2. No painel, clique em **New** e escolha **Blueprint**. Blueprint é o jeito de o Render montar tudo sozinho, a partir do arquivo `render.yaml` do repositório.
3. Na lista de repositórios, escolha `EduardoDelCiel/detetive-sql` e clique em **Connect**. Se ele não aparecer na lista, clique em **Configure GitHub** e dê ao Render acesso a esse repositório.
4. Preencha:
   - **Blueprint Name:** `detetive-sql`
   - **Branch:** `main`

   O Render lê o `render.yaml` e mostra o que vai criar: um **Web Service** chamado `detetive-sql`, no plano **Free**.
5. No campo **DATABASE_URL**, cole o endereço que você copiou do Neon. Só esse campo precisa ser preenchido: as senhas dos usuários do jogo, o Render sorteia sozinho.
6. Clique em **Deploy Blueprint**. Em alguns painéis, o botão se chama **Apply**.
7. Espere de 5 a 10 minutos. Na primeira vez, o Render baixa o que o jogo precisa, constrói o jogo e liga o site. Para acompanhar, abra o serviço `detetive-sql` e a aba **Logs**. Quando dá tudo certo, aparecem estas linhas:

   ```
   Preparando o banco em ep-nome-123456.us-east-1.aws.neon.tech com o usuário neondb_owner...
   Banco pronto: detetive_sistema e detetive_caso, com 8 usuários do jogador.
   ...
   Started DetetiveSqlApplication in 47.5 seconds
   ```

   Logo depois, o serviço fica **Live**.
8. O link do jogo aparece no alto da página do serviço, embaixo do nome: `https://detetive-sql.onrender.com`. Se outra pessoa já usa esse nome no Render, o link ganha umas letras no fim, como `https://detetive-sql-ab12.onrender.com`.

   Abra o link, crie uma conta e jogue a primeira fase para conferir. É esse o link que você manda para o seu cliente.

## O dia a dia

- **O site dorme.** No plano grátis, depois de 15 minutos sem ninguém jogando, o Render desliga o jogo. Quem abre o link depois disso espera de 1 a 2 minutos, enquanto o jogo liga de novo. Dali em diante, tudo fica rápido. Antes de mostrar o jogo para alguém, abra o link uns minutos antes.
- **Nada se perde.** Contas, progresso e ranking ficam no banco do Neon. Eles continuam lá quando o site dorme e quando sai uma versão nova.
- **Publicar uma versão nova.** O trabalho do dia a dia fica na branch `dev`, e o site mostra a branch `main`: um commit na `dev` não muda o site. Para publicar, abra no GitHub um pull request da `dev` para a `main` (**Pull requests** → **New pull request**, com **base** `main` e **compare** `dev`) e faça o merge. Em uns 5 minutos, o Render constrói e publica a versão nova. Enquanto ela não fica pronta, a versão anterior continua no ar. Se a nova der erro, a anterior também continua, e o erro aparece nas abas **Events** e **Logs** do serviço.
- **Os limites do plano grátis:**
  - **Render:** 750 horas de site ligado por mês, o que dá para deixar o jogo no ar o mês inteiro.
  - **Neon:** o banco também dorme, depois de 5 minutos parado. O plano tem um limite de uso por mês (100 "CU-horas") e um limite de espaço, mas os dados do jogo ocupam só alguns megabytes. Para um jogo que algumas pessoas jogam por dia, sobra. Se o limite de um mês acabar, o banco para até o mês seguinte. O consumo aparece no painel do Neon.
- **Para ver o que está acontecendo:** no Render, abra o serviço `detetive-sql`. A aba **Logs** mostra o que o jogo escreve, e a aba **Events** mostra cada versão publicada. No Neon, a página do projeto mostra o banco e o consumo.

## As variáveis do Render

O `render.yaml` cria estas variáveis no serviço. Elas ficam na aba **Environment**:

| Variável | De onde vem | Para que serve |
|---|---|---|
| `DATABASE_URL` | você cola, do Neon | endereço do banco com o administrador do Neon; o jogo usa esse endereço para criar os seus usuários e os seus bancos |
| `SISTEMA_DB_PASSWORD` | o Render sorteia | senha do usuário `detetive_sistema` |
| `CASO_DB_PASSWORD` | o Render sorteia | senha do usuário `detetive_caso` |
| `JOGADOR_DB_PASSWORD` | o Render sorteia | senha dos usuários `detetive_jogador_1` a `detetive_jogador_8` |
| `JOGADOR_DB_USUARIOS` | o `render.yaml` (8) | quantos usuários do jogador existem, um para cada conexão; precisa ser maior que as 5 conexões do SQL do jogador |

O Render ainda define sozinho a variável `PORT`, a porta em que o jogo atende.

Toda vez que sobe, o jogo confere os usuários e os bancos no Neon e acerta as senhas com as do Render. Para trocar uma senha do jogo, basta trocá-la na aba **Environment** e salvar com **Save Changes**, escolhendo publicar de novo. Na subida seguinte, o banco já usa a senha nova. Use uma senha longa, com letras e números sorteados: o Neon recusa senhas fracas.

Para trocar a senha do administrador do Neon (`neondb_owner`), redefina a senha dele no Neon (**Reset password**), copie o endereço novo em **Connect** e cole no `DATABASE_URL` do Render.

## Segurança: o que muda em relação ao computador

No computador, o Docker sobe o PostgreSQL com um superusuário, e o `docker/postgres/01-criar-bancos.sh` usa esse poder para proteger os jogadores. O Neon não dá superusuário a ninguém. Por isso, na internet, as coisas funcionam assim:

- **Um usuário do banco por conexão:** o SQL dos jogadores roda com 8 usuários do banco, de `detetive_jogador_1` a `detetive_jogador_8`, cada conexão com o seu. O banco só deixa uma conexão ver ou derrubar a consulta do mesmo usuário. Assim, um jogador não vê nem derruba a consulta de outro, mesmo sem superusuário.
- **Continua igual:** o validador de SQL, a transação só de leitura e sempre desfeita, os 5 segundos por consulta e o máximo de 200 linhas e 2 MB por resultado.
- **Fica de fora:** o limite de 50 MB de arquivos temporários por consulta, que só um superusuário liga. Na internet, quem segura as consultas pesadas são os 5 segundos.
- **Mensagens de erro:** o jogo traduz as mensagens de erro do banco, e para isso elas precisam vir em inglês. O Neon escreve em inglês, e, se um dia isso mudar, o jogo avisa no log logo na subida.

## Se der errado

O erro aparece na aba **Logs** do serviço, no Render.

| O que aparece | O que fazer |
|---|---|
| `Falta o DATABASE_URL` | O endereço do Neon não foi colado. No Render, abra o serviço, vá em **Environment**, preencha o `DATABASE_URL` e salve. |
| `O DATABASE_URL não é um endereço do PostgreSQL` ou `precisa ter o usuário e a senha` | O endereço foi copiado pela metade ou com algo a mais. No Neon, em **Connect**, copie de novo o endereço que começa com `postgresql://`, com a senha à mostra. |
| `Não deu para preparar o banco` com `password authentication failed` | A senha do endereço está errada ou foi trocada no Neon. Copie o endereço de novo. |
| `têm permissões demais` ou `já existia, criado fora do jogo` | Alguém criou, pelo painel do Neon, usuários com os nomes dos usuários do jogo. Apague esses usuários no Neon e, no Render, clique em **Manual Deploy** e depois em **Deploy latest commit**. |
| `O jogo precisa do PostgreSQL 15 ou mais novo` | O projeto do Neon foi criado com uma versão antiga. Crie outro projeto com a versão mais nova e troque o `DATABASE_URL`. |
| O link demora para abrir | O site estava dormindo. Espere até 2 minutos. |
| **Build failed** | A construção do jogo falhou. As últimas linhas do log dizem o que deu errado. Enquanto isso, a versão anterior continua no ar. |

## Quanto custa

Nada: o jogo usa só os planos grátis do Render e do Neon. Se um dia o jogo precisar ficar sempre ligado, sem os 1 a 2 minutos para acordar, basta mudar o plano do serviço no Render para um plano pago. O código não muda.

## Os arquivos da publicação

| Arquivo | O que faz |
|---|---|
| `render.yaml` | diz ao Render o que criar: o serviço do jogo, no plano grátis, na Virgínia, a partir da branch `main`, com as variáveis |
| `Dockerfile` | a receita da imagem do jogo: o Maven constrói o jogo, e a imagem final leva só o Java e o jogo, sem o código e sem o Maven |
| `.dockerignore` | deixa de fora da imagem tudo o que não é o `pom.xml` e o `src/main`, principalmente o `.env` com as senhas do seu computador |
| `config/BancoNaNuvem.java` | com o `DATABASE_URL`, cria os usuários e os bancos do jogo no Neon antes de o jogo subir |
| `config/UmUsuarioPorConexao.java` | faz cada conexão do SQL do jogador entrar com um usuário do banco só dela |

No computador, nada muda: sem `DATABASE_URL`, o jogo roda como antes, com o Docker Compose e o `.env`.
