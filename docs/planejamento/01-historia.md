# O sumiço do troféu: a história

> **Atenção:** este documento conta a solução do caso. Quem quiser jogar não deve ler.

## Resumo

**O cenário.** O Bug Zero é uma maratona de programação de uma semana, de segunda, 9, a sábado, 14 de novembro de 2026. A equipe campeã recebe o **Pato de Ouro**: um patinho de borracha de bronze banhado a ouro, com 30 cm e 4 kg, símbolo do "debug com patinho" (explicar o código para um patinho até achar o erro). Durante a semana, o pato fica exposto na **Sala do Troféu**, no 2º andar, sob uma redoma de vidro.

A porta da sala só abre com crachá e registra cada tentativa. Crachás de participantes (`BZ-1xxx`) só abrem a sala das 8h às 22h. Crachás da equipe do evento (`BZ-0xxx`) abrem a qualquer hora.

**O crime.** Na sexta-feira, 13 de novembro, véspera da final, o segurança Valdemar passou pela sala às 21h58 e viu o pato no pedestal. Às 23h01, na ronda seguinte, encontrou no lugar um patinho de borracha amarelo comum e um bilhete: "Quack." A câmera do corredor estava coberta com um adesivo do Bug Zero.

**Os suspeitos.**

| Pessoa | Quem é | Por que parece suspeita |
|---|---|---|
| Heitor Vasconcelos | diretor do evento | entrou na sala às 22h15 e vive lembrando que o pato tem seguro de R$ 80 mil |
| Cíntia Moraes | fotógrafa oficial | entrou duas vezes, às 22h07 e às 22h12 |
| Zuleide Santos (Dona Zu) | equipe de limpeza | entrou às 22h35, sozinha |
| Otávio Prates | mentor de banco de dados | o crachá dele abriu a porta às 22h46 |
| Diego Fontes | participante e influenciador | foi barrado na porta às 22h20 e tentou entrar à noite a semana inteira |
| Renata Kobayashi | organização | montou a vitrine e conhece a sala melhor que ninguém |
| Murilo Tavares | participante, equipe Commit Sem Push | visitou a sala seis vezes durante a semana |

**O culpado: Murilo Tavares.** O projeto da equipe dele não compilava, e a apresentação era no sábado. A conta dele foi simples: sem troféu, sem cerimônia; sem cerimônia, mais um dia de prazo.

**Como ele fez.**

1. Passou a semana estudando a sala: seis visitas durante o dia, sempre com o próprio crachá.
2. Na terça, às 22h10, tentou entrar com o próprio crachá e foi barrado. Descobriu que precisava de um crachá da equipe do evento.
3. Na quarta, no almoço do refeitório, o mentor Otávio deixou o crachá cair. Murilo achou e guardou. Otávio só percebeu depois e, como o pessoal da portaria o conhece, foi entrando sem crachá e esqueceu de avisar.
4. Na sexta, às 17h12, Murilo comprou na Loja Oficial a mochila verde-limão da promoção de Sexta-feira 13 e um patinho de borracha amarelo.
5. Perto das 22h45, tapou a câmera do corredor com um adesivo. Às 22h46, entrou na sala com o crachá do Otávio, trocou os patos e deixou o bilhete.
6. Às 22h50, o participante Kauê cruzou com ele na escada: capuz, mochila verde-limão pesada, etiqueta da promoção pendurada.
7. Às 22h52, o crachá do próprio Murilo registrou a volta ao Laboratório 3. Logo ele, que jurou não ter saído de lá a noite toda.

**Como o jogador chega até ele.**

- **Fase 1:** descobre os quatro crachás que entraram na sala entre 22h e 23h.
- **Fase 2:** lê os depoimentos e percebe que o crachá do Otávio estava com outra pessoa.
- **Fase 3:** encontra quem comprou a mesma mochila antes das 22h50 e estava no refeitório quando o crachá sumiu: Diego, Murilo e Renata.
- **Fase 4:** entre os três, Murilo foi quem mais esteve na sala naquela semana.

**Desfecho.** O Pato de Ouro foi encontrado no armário da Commit Sem Push, no Laboratório 3, dentro da mochila verde-limão, ainda com a etiqueta. Murilo devolveu o troféu e pediu desculpas no palco. A equipe foi desclassificada e a cerimônia atrasou duas horas. Otávio ganhou um crachá novo com cordão antiperda, e Diego finalmente gravou seu vídeo com o pato, às 10h da manhã.

**Os crimes do caso**, todos leves: o furto do troféu, ficar com um crachá achado em vez de devolver, usar o crachá de outra pessoa e tapar uma câmera com adesivo.

## Texto de abertura

Para a página inicial do jogo. Não tem spoiler.

> Sexta-feira, 13 de novembro de 2026. Última noite do Bug Zero, a maratona de programação mais barulhenta do país.
>
> Amanhã, às 10h, a equipe campeã levaria para casa o Pato de Ouro: um patinho de borracha de bronze banhado a ouro, com 4 kg de pura tradição.
>
> Às 23h01, na ronda do segurança, o pedestal estava vazio. No lugar do troféu, um patinho de borracha comum e um bilhete: "Quack." A câmera do corredor estava coberta por um adesivo.
>
> Mas o prédio lembra de tudo: cada crachá que encosta numa porta, cada compra feita no evento, cada depoimento dado à segurança. Você tem acesso ao banco de dados. Descubra quem levou o pato antes da cerimônia.

## Texto de encerramento

Para a tela de caso resolvido, antes do ranking.

> Caso encerrado! O culpado é Murilo Tavares, da equipe Commit Sem Push.
>
> O projeto dele não compilava. Sem troféu, não haveria cerimônia, e a equipe ganharia mais um dia de prazo. Na quarta, ele achou o crachá do mentor Otávio no refeitório e guardou. Na sexta, comprou a mochila da promoção e um patinho de borracha, tapou a câmera com um adesivo e entrou na sala às 22h46 com o crachá do Otávio. Às 22h52, o próprio crachá dele registrou a volta ao Laboratório 3, de onde ele jurou nunca ter saído.
>
> O Pato de Ouro foi encontrado no armário da equipe, dentro da mochila verde-limão. A cerimônia atrasou duas horas, mas aconteceu. Quack.

## Linha do tempo

| Quando | O que aconteceu | Onde aparece |
|---|---|---|
| 02 a 06/11 | Renata monta a vitrine da Sala do Troféu (8 entradas) | `acessos` |
| seg 09/11, 08h30 | Heitor e Renata colocam o pato na vitrine | `acessos` |
| seg 09/11, 10h15 | Murilo visita a sala pela primeira vez | `acessos` |
| ter 10/11, 22h10 | Murilo é barrado na porta com o próprio crachá | `acessos` (negado) |
| qua 11/11, 12h24 | Murilo entra no refeitório | `acessos` |
| qua 11/11, 12h31 | último uso do crachá do Otávio antes do furto, no refeitório | `acessos` |
| qua a sex | Murilo volta à sala mais quatro vezes, sempre de dia | `acessos` |
| sex 13/11, 17h12 | Murilo compra a mochila verde-limão e um patinho amarelo | `compras` |
| sex 13/11, 21h58 | ronda do Valdemar: o pato está lá | `acessos`, `depoimentos` |
| 22h07 e 22h12 | Cíntia fotografa o pato | `acessos`, `depoimentos` |
| 22h15 | Heitor confere a iluminação | `acessos`, `depoimentos` |
| 22h20 | Diego é barrado na porta | `acessos` (negado) |
| 22h35 | Zuleide limpa a redoma; o pato ainda está lá | `acessos`, `depoimentos` |
| 22h41 | Otávio compra um suco no Bar do Lounge | `compras` |
| 22h45 | Otávio canta Evidências no karaokê | `depoimentos` |
| 22h46 | o crachá do Otávio abre a sala: Murilo troca os patos | `acessos` |
| 22h50 | Kauê vê alguém de capuz com a mochila na escada | `depoimentos` |
| 22h52 | o crachá do Murilo entra no Laboratório 3 | `acessos` |
| 22h58 | Otávio compra um pastel no Bar do Lounge | `compras` |
| 23h01 | ronda do Valdemar: o pato sumiu | `acessos`, `depoimentos` |
| 23h05 | Rogério nota o adesivo na câmera do corredor | `depoimentos` |
| 23h15 | Bianca compra uma mochila verde-limão, depois do furto | `compras` |
| sex 23h10 a sáb 09h | a segurança colhe os depoimentos | `depoimentos` |
