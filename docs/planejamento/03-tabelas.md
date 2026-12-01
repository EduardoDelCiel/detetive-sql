# Tabelas do caso

As quatro tabelas ficam no banco do caso, que o jogador consulta com um usuário somente leitura. As respostas certas não ficam aqui: elas ficam só no banco do sistema.

## Diagrama

```mermaid
erDiagram
    pessoas ||--o{ acessos : "cracha"
    pessoas ||--o{ depoimentos : "pessoa_id"
    pessoas ||--o{ compras : "pessoa_id"

    pessoas {
        integer id PK
        varchar nome UK "nome completo"
        varchar cracha UK "BZ-0001 a BZ-1999"
        varchar funcao "participante, mentor..."
        varchar equipe "NULL para a equipe do evento"
    }
    acessos {
        integer id PK
        varchar cracha FK "pessoas.cracha"
        varchar local "porta que foi aberta"
        timestamp data_hora "sem fuso horário"
        varchar resultado "liberado ou negado"
    }
    depoimentos {
        integer id PK
        integer pessoa_id FK "pessoas.id"
        timestamp data_hora "quando falou"
        text texto
    }
    compras {
        integer id PK
        integer pessoa_id FK "pessoas.id"
        varchar loja
        varchar produto "inclui a cor"
        numeric valor "em reais"
        timestamp data_hora
    }
```

## Por que `acessos` usa o crachá, e não a pessoa

A fechadura lê o crachá, não a pessoa. É isso que torna o furto possível: o crachá do Otávio abriu a porta, mas quem estava com ele era o Murilo. Por isso:

- `acessos` se liga a `pessoas` pela coluna `cracha`, que é única em `pessoas`;
- `depoimentos` e `compras` se ligam por `pessoa_id`, porque quem dá o depoimento e quem paga é a própria pessoa (as compras do evento são pagas pelo app, com a conta de cada um).

As duas ligações diferentes também fazem parte do desafio: quem junta `acessos.id = pessoas.id` chega a nomes errados.

## Colunas

### pessoas

| Coluna | Tipo | Regras | Exemplo |
|---|---|---|---|
| `id` | `INTEGER` | chave primária | `8` |
| `nome` | `VARCHAR(100)` | obrigatório e único | `Murilo Tavares` |
| `cracha` | `VARCHAR(7)` | obrigatório, único, formato `BZ-0000` | `BZ-1137` |
| `funcao` | `VARCHAR(20)` | obrigatório, um dos valores fixos | `participante` |
| `equipe` | `VARCHAR(40)` | pode ser `NULL`: a equipe do evento não tem time | `Commit Sem Push` |

### acessos

| Coluna | Tipo | Regras | Exemplo |
|---|---|---|---|
| `id` | `INTEGER` | chave primária | `154` |
| `cracha` | `VARCHAR(7)` | obrigatório, chave estrangeira para `pessoas.cracha` | `BZ-0256` |
| `local` | `VARCHAR(30)` | obrigatório, um dos valores fixos | `Sala do Troféu` |
| `data_hora` | `TIMESTAMP` | obrigatório, horário de Brasília, sem fuso | `2026-11-13 22:46:19` |
| `resultado` | `VARCHAR(8)` | `liberado` ou `negado` | `liberado` |

A fechadura só registra quem abre a porta por fora. Para sair, basta empurrar, então não existem registros de saída.

### depoimentos

| Coluna | Tipo | Regras | Exemplo |
|---|---|---|---|
| `id` | `INTEGER` | chave primária | `6` |
| `pessoa_id` | `INTEGER` | obrigatório, chave estrangeira para `pessoas.id` | `4` |
| `data_hora` | `TIMESTAMP` | obrigatório, quando o depoimento foi dado | `2026-11-14 08:10:00` |
| `texto` | `TEXT` | obrigatório | `Lembrei de uma coisa: ...` |

Uma pessoa pode dar mais de um depoimento.

### compras

| Coluna | Tipo | Regras | Exemplo |
|---|---|---|---|
| `id` | `INTEGER` | chave primária | `1` |
| `pessoa_id` | `INTEGER` | obrigatório, chave estrangeira para `pessoas.id` | `8` |
| `loja` | `VARCHAR(30)` | obrigatório, um dos valores fixos | `Loja Oficial` |
| `produto` | `VARCHAR(60)` | obrigatório, com a cor quando houver | `Mochila Bug Zero verde-limão` |
| `valor` | `NUMERIC(8,2)` | obrigatório, maior que zero | `113.13` |
| `data_hora` | `TIMESTAMP` | obrigatório | `2026-11-13 17:12:40` |

Cada linha é um item. Uma compra com dois itens vira duas linhas com o mesmo horário.

## Valores fixos

| Coluna | Valores |
|---|---|
| `pessoas.funcao` | `participante`, `mentor`, `organização`, `segurança`, `limpeza`, `imprensa` |
| `pessoas.cracha` | `BZ-0001` a `BZ-0999` para a equipe do evento; `BZ-1001` a `BZ-1999` para participantes |
| `acessos.local` | `Portaria`, `Auditório`, `Refeitório`, `Lounge`, `Laboratório 1`, `Laboratório 2`, `Laboratório 3`, `Sala de Imprensa`, `Sala do Troféu` |
| `acessos.resultado` | `liberado`, `negado` |
| `compras.loja` | `Loja Oficial`, `Lanchonete`, `Bar do Lounge` |

Os nomes dos locais têm acento de propósito: a pista da fase 1 ensina a conferir com `SELECT DISTINCT`.

## Regras da fechadura

- **Sala do Troféu:** crachás da equipe do evento (`BZ-0xxx`) sempre recebem `liberado`. Crachás de participantes (`BZ-1xxx`) recebem `liberado` das 08:00 às 21:59 e `negado` fora desse horário.
- **Outros locais:** abrem para todos, a qualquer hora, porque é uma maratona.

## Chaves e índices

- Chaves estrangeiras: `acessos.cracha` aponta para `pessoas.cracha`; `depoimentos.pessoa_id` e `compras.pessoa_id` apontam para `pessoas.id`.
- Índices sugeridos: `acessos (local, data_hora)`, `acessos (cracha)`, `compras (pessoa_id)` e `depoimentos (pessoa_id)`. Com alguns milhares de linhas a diferença é pequena, mas é boa prática.
