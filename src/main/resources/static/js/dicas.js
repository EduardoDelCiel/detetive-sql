// A lâmpada de dicas: 4 por fase, da mais fraca até a resposta. Cada dica vem
// do servidor quando o jogador pede, uma de cada vez e sempre da fase em que
// ele está. Tudo entra como texto: nada do que vem da API vira HTML.

import { api } from './api.js';

const $ = (seletor) => document.querySelector(seletor);

function criar(tag, classe, texto) {
  const elemento = document.createElement(tag);
  if (classe) elemento.className = classe;
  if (texto !== undefined) elemento.textContent = texto;
  return elemento;
}

/** O texto da dica, com o que está entre crases virando código. */
function comCodigo(texto) {
  return texto.split('`').map((trecho, indice) => (indice % 2 === 0 ? document.createTextNode(trecho) : criar('code', '', trecho)));
}

function icone(nome) {
  const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
  svg.setAttribute('class', 'icone');
  svg.setAttribute('aria-hidden', 'true');
  const uso = document.createElementNS('http://www.w3.org/2000/svg', 'use');
  uso.setAttribute('href', `#${nome}`);
  svg.append(uso);
  return svg;
}

/**
 * Liga a lâmpada. aoUsarConsulta recebe o SQL de uma dica para pôr no
 * terminal; aoPerderSessao e aoRecarregar tratam um token que não vale mais e
 * uma fase que mudou enquanto o painel estava aberto.
 */
export function criarDicas({ aoUsarConsulta, aoPerderSessao, aoRecarregar }) {
  const botao = $('#botao-dicas');
  const painel = $('#painel-dicas');
  const lista = $('#lista-dicas');
  const erro = $('#erro-dicas');
  let fase = null;
  let caso = null;
  let total = 0;
  let abertas = [];
  let abrindo = false;

  function desenhar() {
    $('#contador-dicas').textContent = `${abertas.length}/${total}`;
    botao.setAttribute('aria-label', `Dicas: ${abertas.length} de ${total} abertas`);
    const itens = [];
    for (let numero = 1; numero <= total; numero += 1) {
      const dica = abertas.find((aberta) => aberta.numero === numero);
      if (dica) itens.push(itemAberto(dica));
      else if (numero === abertas.length + 1) itens.push(itemProximo(numero));
      else itens.push(itemFechado(numero));
    }
    lista.replaceChildren(...itens);
  }

  function itemAberto(dica) {
    const item = criar('li', 'dica-item');
    item.dataset.estado = 'aberta';
    item.dataset.numero = dica.numero;
    item.append(criar('h3', 'dica-item__titulo', dica.numero === total ? `Dica ${dica.numero} · a resposta` : `Dica ${dica.numero}`));
    const texto = criar('p', 'dica-item__texto');
    texto.append(...comCodigo(dica.texto));
    item.append(texto);
    if (dica.consulta) {
      item.append(criar('pre', 'dica-item__consulta', dica.consulta));
      const usar = criar('button', 'botao botao--discreto');
      usar.type = 'button';
      usar.append(icone('icone-terminal'), ' Usar no terminal');
      usar.addEventListener('click', () => {
        aoUsarConsulta(dica.consulta);
        fechar();
      });
      item.append(usar);
    }
    return item;
  }

  function itemProximo(numero) {
    const item = criar('li', 'dica-item');
    item.dataset.estado = 'proxima';
    const abrir = criar('button', 'botao botao--principal', numero === total ? `Ver a resposta (dica ${numero})` : `Ver a dica ${numero}`);
    abrir.type = 'button';
    abrir.prepend(icone('icone-lampada'));
    abrir.addEventListener('click', () => abrirDica(numero, abrir));
    item.append(abrir);
    return item;
  }

  function itemFechado(numero) {
    const item = criar('li', 'dica-item');
    item.dataset.estado = 'fechada';
    item.append(icone('icone-cadeado'), criar('span', '', `Dica ${numero}: abre depois da dica ${numero - 1}`));
    return item;
  }

  async function abrirDica(numero, origem) {
    if (abrindo) return;
    abrindo = true;
    origem.disabled = true;
    erro.hidden = true;
    try {
      const dica = await api.abrirDica(numero, caso, fase);
      if (!abertas.some((aberta) => aberta.numero === dica.numero)) {
        abertas = [...abertas, dica].sort((a, b) => a.numero - b.numero);
      }
      desenhar();
      const nova = lista.querySelector(`[data-numero="${dica.numero}"]`);
      nova?.scrollIntoView({ block: 'nearest' });
      nova?.querySelector('h3')?.setAttribute('tabindex', '-1');
      nova?.querySelector('h3')?.focus({ preventScroll: true });
    } catch (falha) {
      origem.disabled = false;
      if (falha.status === 401) aoPerderSessao();
      else if (falha.status === 409) aoRecarregar();
      else {
        erro.textContent = falha.message;
        erro.hidden = false;
      }
    } finally {
      abrindo = false;
    }
  }

  function abrirPainel() {
    painel.hidden = false;
    botao.setAttribute('aria-expanded', 'true');
  }

  function fechar() {
    painel.hidden = true;
    botao.setAttribute('aria-expanded', 'false');
  }

  botao.addEventListener('click', () => (painel.hidden ? abrirPainel() : fechar()));
  $('#fechar-dicas').addEventListener('click', () => {
    fechar();
    botao.focus();
  });
  document.addEventListener('keydown', (evento) => {
    if (evento.key === 'Escape' && !painel.hidden) {
      fechar();
      botao.focus();
    }
  });
  // Tocar fora do painel fecha as dicas
  document.addEventListener('click', (evento) => {
    if (!painel.hidden && !painel.contains(evento.target) && !botao.contains(evento.target)) fechar();
  });

  return {
    /** Mostra as dicas da fase que veio de GET /fases/atual. */
    mostrar(dados) {
      if (dados.numero !== fase) fechar();
      fase = dados.numero;
      caso = dados.caso?.numero ?? null;
      total = dados.totalDeDicas ?? 0;
      abertas = dados.dicas ?? [];
      $('#fase-das-dicas').textContent = fase;
      erro.hidden = true;
      desenhar();
    },
    fechar,
  };
}
