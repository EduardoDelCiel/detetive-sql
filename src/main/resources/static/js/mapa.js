// O mapa dos casos, como num videogame: os 5 lugares em sequência, ligados por
// caminhos. Quando a pessoa resolve uma fase, o caminho até a próxima se desenha
// e o detetive anda até lá; quando ela resolve um caso, a neblina sai de cima do
// próximo. O desenho que não muda (o chão, os prédios, a montanha) está no
// index.html; aqui ficam os caminhos, as fases, as placas, o detetive e o painel
// do caso escolhido. O que vem do servidor entra como texto, nunca como HTML.

import { formatarDuracao, icone, paragrafos } from './dossie.js';
import { semMovimento } from './efeitos.js';

const $ = (seletor) => document.querySelector(seletor);
const SVG = 'http://www.w3.org/2000/svg';
const LARGURA = 1600; // o tamanho do desenho, em unidades do viewBox
const ALTURA = 900;
const FASES_POR_CASO = 4;
const CHAVE_VISTO = 'detetive-sql:mapa-visto';

/** A porta da Delegacia, de onde o detetive sai. */
const DELEGACIA = [128, 162];

/**
 * Onde fica cada caso no desenho: as 4 fases, o tipo de caminho entre elas, o
 * centro da placa com o nome e as nuvens de neblina ([x, y, raio na largura,
 * raio na altura]) que cobrem o caso enquanto ele está trancado.
 */
const LUGARES = [
  {
    caminho: 'calcada',
    fases: [[150, 252], [118, 362], [165, 472], [234, 578]],
    placa: [378, 462],
    neblina: [],
  },
  {
    caminho: 'terra',
    fases: [[298, 702], [402, 808], [534, 842], [668, 804]],
    placa: [292, 818],
    neblina: [[490, 730, 280, 200], [320, 820, 150, 110], [660, 840, 140, 90]],
  },
  {
    caminho: 'pedras',
    fases: [[792, 714], [888, 634], [862, 534], [940, 440]],
    placa: [695, 372],
    neblina: [[720, 460, 210, 150], [880, 660, 150, 130], [950, 460, 110, 110]],
  },
  {
    caminho: 'trilhos',
    fases: [[1034, 470], [1134, 526], [1244, 544], [1338, 486]],
    placa: [1190, 782],
    neblina: [[1190, 640, 240, 190], [1070, 470, 110, 90], [1330, 500, 120, 100]],
  },
  {
    caminho: 'neve',
    fases: [[1388, 394], [1454, 304], [1406, 214], [1486, 124]],
    placa: [1267, 168],
    neblina: [[1380, 240, 260, 250], [1530, 120, 110, 150], [1250, 300, 170, 130]],
  },
];

/** As paradas do detetive, na ordem: a Delegacia e as fases de cada caso. */
const PARADAS = [DELEGACIA, ...LUGARES.flatMap((lugar) => lugar.fases)];
/** O número da parada de uma fase: a Delegacia é a 0, a fase 1 do caso 1 é a 1, e assim por diante. */
const paradaDa = (caso, ordem) => (caso - 1) * FASES_POR_CASO + ordem;
/** O caso de uma parada (a Delegacia fica com o caso 1). */
const casoDaParada = (parada) => Math.max(1, Math.ceil(parada / FASES_POR_CASO));
/** Para que lado, e quanto, entorta cada trecho; o que não está aqui alterna os lados. */
const ENTORTE = { 0: .12, 4: -.12, 9: .14, 10: -.22, 12: .1, 16: .16, 18: -.16 };

const num = (valor) => Math.round(valor * 10) / 10;

/**
 * Uma curva de A até B, entortada para um lado (uma fração da distância). Sabe
 * o próprio comprimento e o ponto a qualquer distância do começo, com a direção
 * da curva ali: é assim que o detetive anda com o passo igual e que as pedras,
 * os dormentes e as pegadas ficam espalhados por igual.
 */
function curva([ax, ay], [bx, by], entorte) {
  const cx = (ax + bx) / 2 - (by - ay) * entorte;
  const cy = (ay + by) / 2 + (bx - ax) * entorte;
  const ponto = (t) => {
    const u = 1 - t;
    return [u * u * ax + 2 * u * t * cx + t * t * bx, u * u * ay + 2 * u * t * cy + t * t * by];
  };
  const PASSOS = 64;
  const percorrido = [0];
  let anterior = ponto(0);
  for (let passo = 1; passo <= PASSOS; passo += 1) {
    const atual = ponto(passo / PASSOS);
    percorrido.push(percorrido[passo - 1] + Math.hypot(atual[0] - anterior[0], atual[1] - anterior[1]));
    anterior = atual;
  }
  const comprimento = percorrido[PASSOS];
  function emDistancia(distancia) {
    const alvo = Math.min(Math.max(distancia, 0), comprimento);
    let passo = 1;
    while (passo < PASSOS && percorrido[passo] < alvo) passo += 1;
    const fracao = (alvo - percorrido[passo - 1]) / (percorrido[passo] - percorrido[passo - 1] || 1);
    const t = (passo - 1 + fracao) / PASSOS;
    const [x, y] = ponto(t);
    const tx = 2 * (1 - t) * (cx - ax) + 2 * t * (bx - cx);
    const ty = 2 * (1 - t) * (cy - ay) + 2 * t * (by - cy);
    const tamanho = Math.hypot(tx, ty) || 1;
    return { x, y, dx: tx / tamanho, dy: ty / tamanho };
  }
  return { d: `M${ax} ${ay}Q${num(cx)} ${num(cy)} ${bx} ${by}`, comprimento, emDistancia };
}

/**
 * Os trechos de caminho, na ordem: a estrada que chega a cada caso e os 3
 * caminhos entre as fases dele. Cada trecho vai de uma parada à seguinte.
 */
const TRECHOS = PARADAS.slice(1).map((ate, indice) => {
  const caso = Math.floor(indice / FASES_POR_CASO) + 1;
  const ligacao = indice % FASES_POR_CASO === 0;
  return {
    indice,
    caso,
    ligacao,
    fase: indice % FASES_POR_CASO, // a fase que abre o trecho quando é resolvida (0 na estrada)
    estilo: ligacao ? 'estrada' : LUGARES[caso - 1].caminho,
    curva: curva(PARADAS[indice], ate, ENTORTE[indice] ?? (indice % 2 ? .2 : -.2)),
  };
});

// ------------------------------------------------------------ os caminhos

function elementoSvg(tag, classe, atributos = {}) {
  const elemento = document.createElementNS(SVG, tag);
  if (classe) elemento.setAttribute('class', classe);
  for (const [nome, valor] of Object.entries(atributos)) elemento.setAttribute(nome, valor);
  return elemento;
}

const linhaDa = (classe, rota) => elementoSvg('path', classe, { d: rota.d });
const graus = (dx, dy) => num((Math.atan2(dy, dx) * 180) / Math.PI);

/** Pontos ao longo da curva, a cada passo. */
function pontosAoLongo(rota, passo, comeco = passo / 2) {
  const pontos = [];
  for (let distancia = comeco; distancia <= rota.comprimento - passo / 4; distancia += passo) {
    pontos.push(rota.emDistancia(distancia));
  }
  return pontos;
}

/** Uma linha que acompanha a curva a uma distância dela, para um lado ou para o outro (os trilhos). */
function paralela(rota, distancia) {
  const pontos = [rota.emDistancia(0), ...pontosAoLongo(rota, 8, 8), rota.emDistancia(rota.comprimento)];
  return pontos.map(({ x, y, dx, dy }, i) => `${i ? 'L' : 'M'}${num(x - dy * distancia)} ${num(y + dx * distancia)}`).join('');
}

/** Uma marca deitada na direção da curva, um pouco para um lado: pedra ou pegada. */
function marca(classe, { x, y, dx, dy }, lado, rx, ry) {
  const cx = num(x - dy * lado);
  const cy = num(y + dx * lado);
  return elementoSvg('ellipse', classe, { cx, cy, rx, ry, transform: `rotate(${graus(dx, dy)} ${cx} ${cy})` });
}

/** Cada tipo de caminho: de calçada a trilha na neve, e a estrada asfaltada entre os casos. */
const CAMINHOS = {
  estrada: (rota) => [linhaDa('m-estrada-borda', rota), linhaDa('m-estrada', rota), linhaDa('m-estrada-faixa', rota)],
  calcada: (rota) => [linhaDa('m-calcada-borda', rota), linhaDa('m-calcada', rota), linhaDa('m-calcada-juntas', rota)],
  terra: (rota) => [linhaDa('m-terra', rota), linhaDa('m-terra-pedrinhas', rota)],
  pedras: (rota) => pontosAoLongo(rota, 27).map((ponto, i) => marca('m-pedra', ponto, i % 2 ? 4 : -4, i % 3 ? 10 : 11.5, 7.5)),
  trilhos: (rota) => [
    ...pontosAoLongo(rota, 14).map(({ x, y, dx, dy }) => elementoSvg('line', 'm-dormente', {
      x1: num(x - dy * 12), y1: num(y + dx * 12), x2: num(x + dy * 12), y2: num(y - dx * 12),
    })),
    elementoSvg('path', 'm-trilho', { d: paralela(rota, 6.5) }),
    elementoSvg('path', 'm-trilho', { d: paralela(rota, -6.5) }),
  ],
  neve: (rota) => [
    linhaDa('m-trilha-neve', rota),
    ...pontosAoLongo(rota, 15).map((ponto, i) => marca('m-pegada', ponto, i % 2 ? 4.5 : -4.5, 3.6, 2.4)),
  ],
};

// ------------------------------------------------------------ as animações

const suave = (t) => (t < .5 ? 2 * t * t : 1 - ((-2 * t + 2) ** 2) / 2);
const esperar = (ms) => new Promise((pronto) => { setTimeout(pronto, ms); });

/** Chama aCada a cada quadro, com o andamento (de 0 a 1, suavizado), por duracao ms. */
function animar(duracao, aCada) {
  return new Promise((pronto) => {
    const inicio = performance.now();
    const quadro = (agora) => {
      const t = Math.min(1, (agora - inicio) / duracao);
      aCada(suave(t));
      if (t < 1) requestAnimationFrame(quadro);
      else pronto();
    };
    requestAnimationFrame(quadro);
  });
}

// ------------------------------------------------- o que este aparelho já viu

/**
 * O que a pessoa já viu do mapa neste aparelho: até onde o caminho estava
 * desenhado e onde o detetive estava. É assim que o mapa sabe o que é novo e
 * deve aparecer se desenhando.
 */
function lerVisto(agente) {
  try {
    const visto = JSON.parse(localStorage.getItem(`${CHAVE_VISTO}:${agente.toLowerCase()}`));
    if (Number.isInteger(visto?.alcance) && Number.isInteger(visto?.detetive)) return visto;
  } catch {
    // sem armazenamento local: o mapa aparece pronto, sem animação
  }
  return null;
}

function guardarVisto(agente, visto) {
  try {
    localStorage.setItem(`${CHAVE_VISTO}:${agente.toLowerCase()}`, JSON.stringify(visto));
  } catch {
    // fica sem guardar
  }
}

// --------------------------------------------------------------------- o mapa

function criar(tag, classe, texto) {
  const elemento = document.createElement(tag);
  if (classe) elemento.className = classe;
  if (texto !== undefined) elemento.textContent = texto;
  return elemento;
}

function botao(texto, classe, aoClicar) {
  const elemento = criar('button', classe, texto);
  elemento.type = 'button';
  elemento.addEventListener('click', aoClicar);
  return elemento;
}

function posicionar(elemento, [x, y]) {
  elemento.style.setProperty('--x', x);
  elemento.style.setProperty('--y', y);
}

const estrelasEmTexto = (estrelas) => `${'★'.repeat(estrelas)}${'☆'.repeat(3 - estrelas)}`;

/**
 * Cria o mapa. As ações dos botões ficam com quem chama: aoInvestigar(caso)
 * abre ou continua o caso, aoTreinar(caso, ordem) treina uma fase,
 * aoTentarDeNovo(caso) e aoVerResultado(caso) são para os casos resolvidos e
 * aoVerRanking(caso) abre o ranking do caso.
 */
export function criarMapa({ aoInvestigar, aoTreinar, aoTentarDeNovo, aoVerResultado, aoVerRanking }) {
  const palco = $('#mapa-palco');
  const rolagem = $('#mapa-rolagem');
  const camadaDosTrechos = $('#mapa-trechos');
  const mascaras = $('#mapa-mascaras');
  const camadaDasFases = $('#mapa-fases');
  const camadaDasPlacas = $('#mapa-placas');
  const detetive = $('#mapa-detetive');
  const painel = $('#mapa-painel');
  const aviso = $('#mapa-aviso');
  const ficha = $('#ficha-caso');

  let dados = { agente: '', casoAtual: null, casos: [] };
  let casos = new Map();
  let selecionado = 1;
  let geracao = 0; // cada desenho novo do mapa faz a animação do anterior parar
  let tamanho = { largura: 0, altura: 0 };
  let ondeEsta = DELEGACIA;
  let casoDaFicha = null;

  // As nuvens de neblina, uma camada por caso
  const neblinas = new Map(LUGARES.map((lugar, indice) => {
    const nuvens = lugar.neblina.map(([x, y, largura, altura]) => {
      const nuvem = criar('span', 'm-nevoa');
      posicionar(nuvem, [x, y]);
      nuvem.style.setProperty('--l', largura);
      nuvem.style.setProperty('--a', altura);
      nuvem.style.setProperty('--atraso', `${-indice * 2.3}s`);
      return nuvem;
    });
    $('#mapa-neblina').append(...nuvens);
    return [indice + 1, nuvens];
  }));

  /** O detetive fica em (x, y) do desenho: a posição vira pixels do palco, que muda com a tela. */
  function colocarDetetive([x, y]) {
    ondeEsta = [x, y];
    detetive.style.transform = `translate(${num((x * tamanho.largura) / LARGURA)}px, ${num((y * tamanho.altura) / ALTURA)}px)`;
  }

  new ResizeObserver(([entrada]) => {
    tamanho = { largura: entrada.contentRect.width, altura: entrada.contentRect.height };
    colocarDetetive(ondeEsta);
  }).observe(palco);

  /** No celular o mapa rola de lado: traz o ponto (x do desenho) para o meio da tela. */
  function centrar(x, suavemente) {
    if (rolagem.scrollWidth <= rolagem.clientWidth) return;
    const alvo = (x * tamanho.largura) / LARGURA - rolagem.clientWidth / 2;
    rolagem.scrollTo({ left: Math.max(0, alvo), behavior: suavemente && !semMovimento() ? 'smooth' : 'auto' });
  }

  // ------------------------------------------------------ o estado de cada parte

  /** Se o trecho já está aberto: a estrada, quando o caso abre; os outros, quando a fase de antes é resolvida. */
  function aberto(trecho) {
    const caso = casos.get(trecho.caso);
    if (!caso) return false;
    if (trecho.ligacao) return caso.liberado;
    return Boolean(caso.fases.find(({ ordem }) => ordem === trecho.fase)?.concluida);
  }

  /** O caso foi aberto alguma vez (já tem fase alcançada, ou está resolvido)? */
  const comecado = (caso) => caso.resolvido || caso.emAndamento || caso.fases.some(({ liberada }) => liberada);

  /** O estado de uma fase no mapa: concluida, atual (a próxima a jogar) ou bloqueada. */
  function estadoDa(caso, fase) {
    if (fase.atual) return 'atual';
    if (fase.concluida) return 'concluida';
    if (caso.liberado && !comecado(caso) && fase.ordem === 1) return 'atual';
    return 'bloqueada';
  }

  /** Onde o detetive fica: na fase aberta do caso em investigação, ou na ponta do caminho desenhado. */
  function paradaDoDetetive(alcance) {
    const atual = casos.get(dados.casoAtual);
    const fase = atual?.emAndamento && atual.fases.find((umaFase) => umaFase.atual);
    return fase ? paradaDa(atual.numero, fase.ordem) : alcance;
  }

  // ------------------------------------------------------------- o desenho

  /** Desenha os trechos abertos; os trechos novos ficam escondidos por uma máscara, até se desenharem. */
  function desenharTrechos(abertos, novos) {
    mascaras.replaceChildren();
    const revelar = new Map();
    camadaDosTrechos.replaceChildren(...TRECHOS.map((trecho) => {
      const caso = casos.get(trecho.caso);
      const grupo = elementoSvg('g', `m-trecho m-trecho--${trecho.estilo}`);
      if (abertos[trecho.indice]) {
        grupo.append(...CAMINHOS[trecho.estilo](trecho.curva));
        if (novos.has(trecho.indice)) {
          const id = `mapa-revelar-${trecho.indice}`;
          const tinta = elementoSvg('path', 'm-revelar', { d: trecho.curva.d, pathLength: 1 });
          const mascara = elementoSvg('mask', '', { id, maskUnits: 'userSpaceOnUse', x: 0, y: 0, width: LARGURA, height: ALTURA });
          mascara.append(tinta);
          mascaras.append(mascara);
          grupo.setAttribute('mask', `url(#${id})`);
          revelar.set(trecho.indice, { grupo, tinta, mascara });
        }
      } else if (caso?.liberado) {
        // o caminho que ainda vai abrir, só rabiscado
        grupo.append(linhaDa('m-rascunho', trecho.curva));
      }
      return grupo;
    }));
    return revelar;
  }

  function nomeDoEstado(estado) {
    return { atual: 'a próxima a investigar', concluida: 'resolvida', bloqueada: 'bloqueada' }[estado];
  }

  /** As fases dos casos abertos, como botões em cima do desenho. */
  function desenharFases(escondidas) {
    const botoes = [];
    for (const [indice, lugar] of LUGARES.entries()) {
      const caso = casos.get(indice + 1);
      if (!caso?.liberado) continue;
      for (const fase of caso.fases) {
        const ponto = lugar.fases[fase.ordem - 1];
        if (!ponto) continue;
        const estado = estadoDa(caso, fase);
        const parada = paradaDa(caso.numero, fase.ordem);
        const elemento = botao('', 'm-fase', () => clicarNaFase(caso, fase, estado));
        posicionar(elemento, ponto);
        // a fase onde um caminho novo chega fica bloqueada até o detetive chegar nela
        const mostrado = escondidas.has(parada) && estado !== 'concluida' ? 'bloqueada' : estado;
        elemento.dataset.estado = mostrado;
        elemento.dataset.final = estado;
        elemento.dataset.parada = parada;
        elemento.dataset.caso = caso.numero;
        if (escondidas.has(`caso-${caso.numero}`)) elemento.dataset.escondida = '';
        elemento.setAttribute('aria-label', `Caso ${caso.numero}, fase ${fase.ordem}: ${fase.conceito}, ${nomeDoEstado(estado)}`);
        elemento.title = estado === 'bloqueada' ? `Fase ${fase.ordem}: bloqueada` : `Fase ${fase.ordem}: ${fase.titulo}`;
        elemento.append(mostrado === 'bloqueada' ? icone('icone-cadeado') : criar('span', 'm-fase__numero', String(fase.ordem)));
        if (mostrado === 'concluida') {
          const visto = criar('span', 'm-fase__visto');
          visto.append(icone('icone-check'));
          elemento.append(visto);
        }
        botoes.push(elemento);
      }
    }
    camadaDasFases.replaceChildren(...botoes);
  }

  /** Atualiza a fase quando o detetive chega nela: o cadeado sai e a fase pula na tela. */
  function chegarNaFase(parada) {
    const elemento = camadaDasFases.querySelector(`[data-parada="${parada}"]`);
    if (!elemento || elemento.dataset.estado === elemento.dataset.final) return;
    elemento.dataset.estado = elemento.dataset.final;
    if (elemento.dataset.final !== 'bloqueada') {
      elemento.querySelector('.icone')?.remove();
      const ordem = Number(elemento.dataset.parada) - (Number(elemento.dataset.caso) - 1) * FASES_POR_CASO;
      elemento.prepend(criar('span', 'm-fase__numero', String(ordem)));
    }
    elemento.classList.remove('m-pular');
    void elemento.offsetWidth; // tirar e pôr a classe de novo reinicia a animação
    elemento.classList.add('m-pular');
  }

  /** As placas com o nome de cada caso: as dos casos trancados ficam por cima da neblina. */
  function desenharPlacas(trancadosPorEnquanto) {
    camadaDasPlacas.replaceChildren(...LUGARES.map((lugar, indice) => {
      const numero = indice + 1;
      const caso = casos.get(numero);
      const placa = botao('', 'm-placa', () => selecionar(numero, { focar: true, rolar: true }));
      posicionar(placa, lugar.placa);
      placa.dataset.caso = numero;
      preencherPlaca(placa, caso, trancadosPorEnquanto.has(numero));
      return placa;
    }));
  }

  function preencherPlaca(placa, caso, trancada) {
    const numero = Number(placa.dataset.caso);
    const estado = !caso ? 'em-breve' : trancada || !caso.liberado ? 'trancado' : caso.resolvido ? 'resolvido' : 'aberto';
    placa.dataset.estado = estado;
    const topo = criar('small', 'm-placa__numero', `Caso ${numero}`);
    if (estado === 'trancado') topo.prepend(icone('icone-cadeado'));
    const nome = criar('strong', 'm-placa__nome', caso ? caso.titulo : 'Em breve');
    const partes = [topo, nome];
    if (estado === 'resolvido' && caso.estrelas) {
      const estrelas = criar('span', 'm-placa__estrelas', estrelasEmTexto(caso.estrelas));
      estrelas.setAttribute('aria-label', `${caso.estrelas} de 3 estrelas`);
      partes.push(estrelas);
    }
    placa.replaceChildren(...partes);
    const situacao = { 'em-breve': 'em breve', trancado: 'trancado', resolvido: 'resolvido', aberto: 'aberto' }[estado];
    placa.setAttribute('aria-label', `Caso ${numero}${caso ? `, ${caso.titulo}` : ''}: ${situacao}`);
    placa.setAttribute('aria-pressed', String(numero === selecionado));
  }

  /** A neblina e a vida (a roda-gigante, o fantasma, a fumaça) de cada caso, conforme ele está trancado ou não. */
  function mostrarNeblina(trancadosPorEnquanto) {
    for (const [numero, nuvens] of neblinas) {
      const trancado = !casos.get(numero)?.liberado || trancadosPorEnquanto.has(numero);
      for (const nuvem of nuvens) nuvem.toggleAttribute('data-dissipada', !trancado);
    }
    for (const vida of document.querySelectorAll('.m-vida[data-caso]')) {
      const numero = Number(vida.dataset.caso);
      vida.toggleAttribute('data-trancado', !casos.get(numero)?.liberado || trancadosPorEnquanto.has(numero));
    }
  }

  /** A neblina sai de cima do caso que acabou de abrir, e a placa e as fases dele aparecem. */
  async function abrirCaminhoPara(numero, minha) {
    const caso = casos.get(numero);
    centrar(LUGARES[numero - 1].fases[0][0], true);
    for (const nuvem of neblinas.get(numero) ?? []) nuvem.toggleAttribute('data-dissipada', true);
    document.querySelector(`.m-vida[data-caso="${numero}"]`)?.removeAttribute('data-trancado');
    const placa = camadaDasPlacas.querySelector(`[data-caso="${numero}"]`);
    if (placa) {
      preencherPlaca(placa, caso, false);
      placa.classList.add('m-pular');
    }
    await esperar(650);
    if (minha !== geracao) return;
    for (const fase of camadaDasFases.querySelectorAll(`[data-caso="${numero}"][data-escondida]`)) {
      fase.removeAttribute('data-escondida');
      fase.classList.add('m-pular');
    }
  }

  /** Desenha um trecho novo; com andar, o detetive vai junto, do começo ao fim do trecho. */
  async function percorrer(trecho, revelar, andar, minha) {
    const { curva: rota } = trecho;
    const duracao = Math.min(1700, Math.max(750, rota.comprimento * 6.5));
    const fim = rota.emDistancia(rota.comprimento);
    centrar((rota.emDistancia(0).x + fim.x) / 2, true);
    if (andar) detetive.classList.add('m-detetive--andando');
    await animar(duracao, (andamento) => {
      if (minha !== geracao) return;
      revelar?.tinta.style.setProperty('stroke-dashoffset', String(1 - andamento));
      if (andar) {
        const { x, y } = rota.emDistancia(andamento * rota.comprimento);
        colocarDetetive([x, y]);
      }
    });
    detetive.classList.remove('m-detetive--andando');
    if (revelar && minha === geracao) {
      revelar.grupo.removeAttribute('mask');
      revelar.mascara.remove();
    }
  }

  // --------------------------------------------------------------- o painel

  /** Escolhe o caso do painel; com fase, a fase fica em destaque na lista. */
  function selecionar(numero, { fase = null, focar = false, rolar = false } = {}) {
    selecionado = numero;
    for (const placa of camadaDasPlacas.children) {
      placa.setAttribute('aria-pressed', String(Number(placa.dataset.caso) === numero));
    }
    desenharPainel(fase);
    if (rolar && painel.getBoundingClientRect().top > window.innerHeight * .7) {
      painel.scrollIntoView({ behavior: semMovimento() ? 'auto' : 'smooth', block: 'nearest' });
    }
    if (focar) {
      const alvo = (fase && painel.querySelector(`[data-ordem="${fase}"] button`)) || painel.querySelector('#mapa-painel-titulo');
      alvo?.focus({ preventScroll: true });
    }
  }

  function clicarNaFase(caso, fase, estado) {
    if (estado === 'atual' && caso.emAndamento) {
      aoInvestigar(caso.numero);
    } else if (estado === 'atual') {
      abrirFicha(caso);
    } else {
      selecionar(caso.numero, { fase: fase.ordem, focar: true, rolar: true });
    }
  }

  function situacaoDo(caso) {
    if (!caso.liberado) return `Trancado: resolva o caso ${caso.numero - 1} para abrir este.`;
    if (caso.emAndamento) {
      const atual = caso.fases.find(({ atual: aberta }) => aberta);
      const fase = atual ? `fase ${atual.ordem} de ${caso.fases.length}` : 'em andamento';
      return caso.resolvido ? `Nova tentativa em andamento: ${fase}.` : `Em investigação: ${fase}.`;
    }
    if (caso.resolvido) return 'Caso resolvido!';
    return 'Caso novo: comece pela fase 1.';
  }

  function listaDeFases(caso, destaque) {
    const lista = criar('ol', 'mapa__fases');
    lista.setAttribute('aria-label', 'Fases do caso');
    for (const fase of caso.fases) {
      const estado = caso.liberado ? estadoDa(caso, fase) : 'bloqueada';
      const item = criar('li', 'mapa__fase');
      item.dataset.estado = estado;
      item.dataset.ordem = fase.ordem;
      if (fase.ordem === destaque) item.dataset.destaque = '';
      const marcaDaFase = criar('span', 'mapa__fase-marca');
      marcaDaFase.append(estado === 'bloqueada' ? icone('icone-cadeado') : estado === 'concluida' ? icone('icone-check') : String(fase.ordem));
      const texto = criar('span', 'mapa__fase-texto');
      const titulo = estado === 'bloqueada' && !fase.concluida ? `Fase ${fase.ordem}` : `Fase ${fase.ordem} · ${fase.titulo}`;
      texto.append(criar('strong', '', titulo), criar('small', '', `SQL · ${fase.conceito}`));
      item.append(marcaDaFase, texto);
      if (fase.concluida && caso.liberado) {
        const treino = botao('Treinar', 'botao botao--discreto mapa__treinar', () => aoTreinar(caso.numero, fase.ordem));
        treino.setAttribute('aria-label', `Treinar a fase ${fase.ordem}: ${fase.titulo}`);
        treino.title = 'Jogar de novo esta fase. O treino não conta no ranking.';
        item.append(treino);
      }
      lista.append(item);
    }
    return lista;
  }

  function acoesDo(caso) {
    const acoes = criar('div', 'mapa__acoes');
    const principal = (texto, aoClicar, nomeDoIcone) => {
      const elemento = botao('', 'botao botao--principal', aoClicar);
      elemento.append(icone(nomeDoIcone), texto);
      elemento.dataset.principal = '';
      return elemento;
    };
    const secundario = (texto, aoClicar) => botao(texto, 'botao', aoClicar);
    if (!caso.liberado) {
      acoes.append(secundario('Ranking do caso', () => aoVerRanking(caso.numero)));
    } else if (caso.emAndamento) {
      acoes.append(principal('Continuar investigação', () => aoInvestigar(caso.numero), 'icone-lupa'),
        secundario('Reler a história', () => abrirFicha(caso)),
        secundario('Ranking do caso', () => aoVerRanking(caso.numero)));
    } else if (caso.resolvido) {
      acoes.append(principal('Tentar de novo', () => aoTentarDeNovo(caso.numero), 'icone-de-novo'),
        secundario('Ver o resultado', () => aoVerResultado(caso.numero)),
        secundario('Reler a história', () => abrirFicha(caso)),
        secundario('Ranking do caso', () => aoVerRanking(caso.numero)));
    } else {
      acoes.append(principal('Abrir o caso', () => abrirFicha(caso), 'icone-pasta'),
        secundario('Ranking do caso', () => aoVerRanking(caso.numero)));
    }
    return acoes;
  }

  function desenharPainel(destaque = null) {
    const numero = selecionado;
    const caso = casos.get(numero);
    const partes = [];
    const todosResolvidos = dados.casos.length === LUGARES.length && dados.casos.every(({ resolvido }) => resolvido);
    if (todosResolvidos) {
      const total = dados.casos.reduce((soma, { estrelas }) => soma + (estrelas ?? 0), 0);
      partes.push(criar('p', 'mapa__campanha',
        `Campanha completa! Você resolveu os ${LUGARES.length} casos e tem ${total} de ${LUGARES.length * 3} estrelas.`));
    }
    partes.push(criar('p', 'rotulo', caso ? `Caso ${numero} · ${caso.lugar}` : `Caso ${numero}`));
    const titulo = criar('h2', 'mapa__titulo-caso', caso ? caso.titulo : 'Em breve');
    titulo.id = 'mapa-painel-titulo';
    titulo.tabIndex = -1;
    partes.push(titulo);
    if (!caso) {
      partes.push(criar('p', 'mapa__situacao', 'Este caso ainda está sendo escrito. Volte daqui a pouco!'));
      painel.replaceChildren(...partes);
      return;
    }
    partes.push(criar('p', 'mapa__situacao', situacaoDo(caso)));
    if (caso.resolvido && caso.estrelas) {
      const melhor = criar('p', 'mapa__melhor');
      const estrelas = criar('span', 'mapa__estrelas-caso', estrelasEmTexto(caso.estrelas));
      estrelas.setAttribute('role', 'img');
      estrelas.setAttribute('aria-label', `${caso.estrelas} de 3 estrelas`);
      melhor.append(estrelas, ` Melhor tempo no ranking: ${formatarDuracao((caso.segundos ?? 0) * 1000)}`);
      partes.push(melhor);
    }
    partes.push(listaDeFases(caso, destaque));
    if (caso.liberado && caso.fases.some(({ concluida }) => concluida)) {
      partes.push(criar('p', 'dica mapa__dica', 'Treinar uma fase resolvida não conta no ranking nem muda o seu tempo.'));
    }
    partes.push(acoesDo(caso));
    painel.replaceChildren(...partes);
  }

  // -------------------------------------------------------------- a ficha

  /** A ficha do caso: a história e o botão de começar (ou continuar). */
  function abrirFicha(caso) {
    casoDaFicha = caso.numero;
    $('#ficha-caso-numero').textContent = `Caso nº ${String(caso.numero).padStart(3, '0')} · ${caso.lugar}`;
    $('#ficha-caso-titulo').textContent = caso.titulo;
    $('#ficha-caso-historia').replaceChildren(...paragrafos(caso.historia ?? ''));
    $('#ficha-caso-comecar').textContent = caso.emAndamento ? 'Continuar a investigação'
      : caso.resolvido ? 'Ver o resultado' : 'Começar a investigação';
    ficha.returnValue = '';
    if (!ficha.open) ficha.showModal();
  }

  ficha.addEventListener('close', () => {
    if (ficha.returnValue === 'comecar' && casoDaFicha) aoInvestigar(casoDaFicha);
  });

  // -------------------------------------------------------------- o aviso

  /** O aviso por cima do mapa, com um botão para o próximo passo. */
  function avisar(texto, acao) {
    const partes = [criar('span', 'mapa__aviso-texto', texto)];
    if (acao) {
      const elemento = botao('', 'botao botao--principal', () => {
        fecharAviso();
        acao.aoClicar();
      });
      elemento.append(icone(acao.icone ?? 'icone-lupa'), acao.texto);
      partes.push(elemento);
    }
    const fechar = botao('×', 'mapa__aviso-fechar', fecharAviso);
    fechar.setAttribute('aria-label', 'Fechar o aviso');
    partes.push(fechar);
    aviso.replaceChildren(...partes);
    aviso.hidden = false;
    aviso.classList.remove('m-pular');
    void aviso.offsetWidth;
    aviso.classList.add('m-pular');
    return aviso.querySelector('.botao');
  }

  function fecharAviso() {
    aviso.hidden = true;
    aviso.replaceChildren();
  }

  /** Depois das animações: o aviso do que abriu e o foco no próximo passo. */
  function depois(vindoDe, abriuCaso) {
    if ($('#mapa').hidden) return;
    const caso = casos.get(selecionado);
    let foco = null;
    if (vindoDe === 'cadastro' && caso && !comecado(caso)) {
      abrirFicha(caso);
      return;
    }
    if (vindoDe === 'fase' && caso?.emAndamento) {
      const atual = caso.fases.find(({ atual: aberta }) => aberta);
      if (atual) {
        foco = avisar(`Pista confirmada! O caminho até a fase ${atual.ordem} está aberto.`,
          { texto: `Investigar a fase ${atual.ordem}`, aoClicar: () => aoInvestigar(caso.numero) });
      }
    } else if (vindoDe === 'caso' && abriuCaso && casos.get(abriuCaso)) {
      const novo = casos.get(abriuCaso);
      foco = avisar(`Caso ${novo.numero} liberado: ${novo.titulo}${/[?!.]$/.test(novo.titulo) ? '' : '!'}`,
        { texto: 'Abrir o caso', icone: 'icone-pasta', aoClicar: () => abrirFicha(novo) });
    } else if (vindoDe === 'caso' && dados.casos.length === LUGARES.length && dados.casos.every(({ resolvido }) => resolvido)) {
      foco = avisar('Campanha completa! Você resolveu todos os casos. Confira o ranking geral.',
        { texto: 'Ver o ranking', icone: 'icone-estrela', aoClicar: () => aoVerRanking(0) });
    } else if (vindoDe === 'caso' && caso?.resolvido && caso.numero < LUGARES.length && !casos.has(caso.numero + 1)) {
      // o próximo caso ainda não chegou ao servidor: a placa dele diz "Em breve"
      foco = avisar(`Caso ${caso.numero} resolvido! O próximo caso chega em breve.`,
        { texto: 'Ranking do caso', icone: 'icone-estrela', aoClicar: () => aoVerRanking(caso.numero) });
    } else if (vindoDe === 'treino') {
      foco = avisar('Treino concluído! O treino não conta no ranking.');
    }
    (foco ?? painel.querySelector('[data-principal]') ?? painel.querySelector('#mapa-painel-titulo'))
      ?.focus({ preventScroll: true });
  }

  // ------------------------------------------------------------- mostrar

  /**
   * Desenha o mapa com o que veio do servidor (GET /mapa). vindoDe diz de onde
   * a pessoa chegou ('cadastro', 'fase', 'caso' ou 'treino'): o que abriu desde
   * a última vez se desenha, e o aviso mostra o próximo passo.
   */
  async function mostrar(novosDados, { vindoDe } = {}) {
    geracao += 1;
    const minha = geracao;
    dados = novosDados;
    casos = new Map(dados.casos.map((caso) => [caso.numero, caso]));
    fecharAviso();
    const rect = palco.getBoundingClientRect();
    tamanho = { largura: rect.width, altura: rect.height };
    $('#mapa-agente').textContent = dados.agente;
    $('#mapa-estrelas').textContent = dados.casos.reduce((soma, { estrelas }) => soma + (estrelas ?? 0), 0);
    $('#mapa-estrelas-total').textContent = dados.casos.length * 3;

    const abertos = TRECHOS.map(aberto);
    const alcance = abertos.includes(false) ? abertos.indexOf(false) : TRECHOS.length;
    const destino = paradaDoDetetive(alcance);
    const agora = { alcance, detetive: destino };
    const comProgresso = dados.casos.some(comecado);
    const visto = lerVisto(dados.agente) ?? (comProgresso ? agora : { alcance: 0, detetive: 0 });
    guardarVisto(dados.agente, agora);

    const animado = !semMovimento();
    const novos = new Set();
    if (animado) for (let indice = visto.alcance; indice < alcance; indice += 1) novos.add(indice);
    const andar = animado && destino > visto.detetive && destino - visto.detetive <= 8;
    const casosNovos = new Set([...novos].filter((indice) => TRECHOS[indice].ligacao).map((indice) => TRECHOS[indice].caso));
    // os casos que abriram desde a última visita, com ou sem animação: o aviso vale para todo mundo
    const liberados = [];
    for (let indice = visto.alcance; indice < alcance; indice += 1) {
      if (TRECHOS[indice].ligacao) liberados.push(TRECHOS[indice].caso);
    }
    // as fases onde os trechos novos chegam começam com o estado de antes, e as dos casos novos, escondidas
    const escondidas = new Set([...novos].map((indice) => indice + 1));
    for (const numero of casosNovos) escondidas.add(`caso-${numero}`);

    const revelar = desenharTrechos(abertos, novos);
    desenharFases(escondidas);
    desenharPlacas(casosNovos);
    mostrarNeblina(casosNovos);
    colocarDetetive(PARADAS[andar ? visto.detetive : destino]);
    detetive.hidden = false;
    selecionado = vindoDe === 'treino' && casos.has(dados.casoAtual) ? dados.casoAtual : casoDaParada(destino);
    if (!casos.has(selecionado) && dados.casos.length) selecionado = dados.casos[dados.casos.length - 1].numero;
    desenharPainel();
    centrar(PARADAS[andar ? visto.detetive : destino][0], false);

    const ultimo = Math.max(alcance, destino);
    const primeiro = Math.min(andar ? visto.detetive : Infinity, novos.size ? Math.min(...novos) : Infinity);
    if (primeiro < ultimo) {
      await esperar(350);
      for (let indice = primeiro; indice < ultimo; indice += 1) {
        if (minha !== geracao) return;
        const trecho = TRECHOS[indice];
        const anda = andar && indice >= visto.detetive && indice < destino;
        if (!anda && !novos.has(indice)) continue;
        // a estrada até um caso novo: primeiro a neblina sai, depois o caminho se desenha
        if (novos.has(indice) && trecho.ligacao) await abrirCaminhoPara(trecho.caso, minha);
        if (minha !== geracao) return;
        await percorrer(trecho, revelar.get(indice), anda, minha);
        if (minha !== geracao) return;
        chegarNaFase(indice + 1);
      }
      if (minha !== geracao) return;
      colocarDetetive(PARADAS[destino]);
      centrar(PARADAS[destino][0], true);
    }
    depois(vindoDe, liberados.pop());
  }

  /** Para a animação: a pessoa saiu do mapa antes de ela terminar. */
  function parar() {
    geracao += 1;
    fecharAviso();
  }

  return { mostrar, parar };
}
