// O ranking: a sua posição, as primeiras colocações, quem está logo antes e logo
// depois de você e as regras do tempo. Há o ranking de cada caso e o geral, que
// soma todos os casos. A lista não tem fim: o botão "Ver mais colocações" traz as
// próximas. Tudo entra como texto: o nome de cada agente foi digitado por quem
// jogou e nunca vira HTML.

import { api } from './api.js';
import { duracaoFalada, formatarDuracao } from './dossie.js';

function criar(tag, classe, texto) {
  const elemento = document.createElement(tag);
  if (classe) elemento.className = classe;
  if (texto !== undefined) elemento.textContent = texto;
  return elemento;
}

const tempo = (segundos) => formatarDuracao(segundos * 1000);
const ordinal = (posicao) => `${posicao}º`;
const quantas = (numero, uma, varias) => `${numero} ${numero === 1 ? uma : varias}`;

/** A posição, com a medalha dos 3 primeiros, e o nome, marcando quem é você. */
function comecoDaLinha(colocacao, ehVoce, detalhes) {
  const registro = document.createElement('tr');
  if (ehVoce) {
    registro.className = 'ranking__voce';
    registro.setAttribute('aria-current', 'true');
  }
  const posicao = criar('td', 'ranking__posicao');
  posicao.append(criar('span', `ranking__medalha ranking__medalha--${Math.min(colocacao.posicao, 4)}`, ordinal(colocacao.posicao)));
  const nome = criar('td', 'ranking__nome', colocacao.nome);
  if (ehVoce) nome.append(criar('small', 'ranking__marca', ' (você)'));
  // no celular, os números das colunas extras aparecem aqui, embaixo do nome
  nome.append(criar('small', 'ranking__detalhes', detalhes));
  registro.append(posicao, nome);
  return registro;
}

/** Uma linha do ranking de um caso: tempo, consultas e dicas. */
function linhaDoCaso(colocacao, ehVoce) {
  const registro = comecoDaLinha(colocacao, ehVoce,
    `${quantas(colocacao.consultas, 'consulta', 'consultas')} · ${quantas(colocacao.dicas, 'dica', 'dicas')}`);
  const celulaDoTempo = criar('td', 'ranking__tempo', tempo(colocacao.segundos));
  const somado = colocacao.segundos - colocacao.segundosReais;
  if (somado > 0) {
    celulaDoTempo.title = `Tempo real ${tempo(colocacao.segundosReais)}; dicas e erros somaram ${duracaoFalada(somado)}`;
    celulaDoTempo.append(criar('small', 'ranking__somado', `+${duracaoFalada(somado)} de dicas e erros`));
  }
  if (colocacao.tentativa > 1) {
    celulaDoTempo.append(criar('small', 'ranking__tentativa', `na ${colocacao.tentativa}ª tentativa`));
  }
  registro.append(celulaDoTempo,
    criar('td', 'numero ranking__coluna-extra', String(colocacao.consultas)),
    criar('td', 'numero ranking__coluna-extra', String(colocacao.dicas)));
  return registro;
}

/** Uma linha do ranking geral: casos resolvidos, tempo somado e estrelas. */
function linhaGeral(colocacao, ehVoce) {
  const registro = comecoDaLinha(colocacao, ehVoce, quantas(colocacao.estrelas, 'estrela', 'estrelas'));
  registro.append(criar('td', 'numero', String(colocacao.casos)),
    criar('td', 'ranking__tempo', tempo(colocacao.segundos)),
    criar('td', 'numero ranking__coluna-extra', `★ ${colocacao.estrelas}`));
  return registro;
}

/** As colunas de cada ranking: o título, a classe e a explicação que aparece ao passar o mouse. */
const COLUNAS = {
  caso: [
    ['#', '', 'Posição'],
    ['Agente', '', 'Nome de detetive'],
    ['Tempo', '', 'Tempo no ranking: o tempo de investigação mais o que as dicas e os erros somam'],
    ['Consultas', 'numero ranking__coluna-extra', 'Quantas vezes a pessoa executou SQL'],
    ['Dicas', 'numero ranking__coluna-extra', 'Quantas dicas a pessoa abriu'],
  ],
  geral: [
    ['#', '', 'Posição'],
    ['Agente', '', 'Nome de detetive'],
    ['Casos', 'numero', 'Quantos casos a pessoa resolveu'],
    ['Tempo', '', 'A soma do tempo no ranking da melhor tentativa de cada caso'],
    ['Estrelas', 'numero ranking__coluna-extra', 'A soma das estrelas da melhor tentativa de cada caso'],
  ],
};

/** Uma linha com "…": entre ela e a de cima, há colocações que não estão na lista. */
function separador(colunas) {
  const registro = document.createElement('tr');
  registro.className = 'ranking__separador';
  const reticencias = criar('td', '', '…');
  reticencias.colSpan = colunas;
  registro.append(reticencias);
  return registro;
}

/**
 * Guarda as colocações que chegaram e anda o topo: o topo é até onde a lista já
 * está completa a partir do 1º. Quando as colocações perto de você encostam na
 * lista de cima, as duas viram uma só.
 */
function juntar(estado, colocacoes) {
  for (const colocacao of colocacoes) estado.linhas.set(colocacao.posicao, colocacao);
  while (estado.linhas.has(estado.topo + 1)) estado.topo += 1;
}

function tabela({ linhas, topo, total, voce, tipo }) {
  const colunas = COLUNAS[tipo];
  const linha = tipo === 'geral' ? linhaGeral : linhaDoCaso;
  const quadro = criar('table', `ranking__tabela ranking__tabela--${tipo}`);
  const cabecalho = quadro.createTHead().insertRow();
  for (const [titulo, classe, explicacao] of colunas) {
    const coluna = criar('th', classe, titulo);
    coluna.scope = 'col';
    coluna.title = explicacao;
    cabecalho.append(coluna);
  }
  const corpo = quadro.createTBody();
  const ehVoce = (colocacao) => colocacao.posicao === voce?.posicao;
  for (let posicao = 1; posicao <= topo; posicao += 1) corpo.append(linha(linhas.get(posicao), ehVoce(linhas.get(posicao))));
  // o que veio de mais longe (as colocações em volta da sua), com "…" onde a lista tem buraco
  let anterior = topo;
  for (const colocacao of [...linhas.values()].filter(({ posicao }) => posicao > topo).sort((a, b) => a.posicao - b.posicao)) {
    if (colocacao.posicao > anterior + 1) corpo.append(separador(colunas.length));
    corpo.append(linha(colocacao, ehVoce(colocacao)));
    anterior = colocacao.posicao;
  }
  if (anterior < total) corpo.append(separador(colunas.length));
  const rolagem = criar('div', 'ranking__rolagem');
  rolagem.append(quadro);
  return rolagem;
}

/** A sua posição e o seu tempo no ranking do caso. */
function frase({ voce, total, tentativaAtual }) {
  const paragrafo = criar('p', 'ranking__frase');
  paragrafo.append('Você ficou em ', criar('strong', '', `${ordinal(voce.posicao)} lugar`),
    ` entre ${total} ${total === 1 ? 'detetive' : 'detetives'}.`);
  const somado = voce.segundos - voce.segundosReais;
  if (somado > 0) {
    paragrafo.append(` Seu tempo no ranking é ${tempo(voce.segundos)}: ${tempo(voce.segundosReais)} de investigação`
      + ` + ${duracaoFalada(somado)} de dicas e erros.`);
  }
  if (tentativaAtual && voce.tentativa !== tentativaAtual) {
    paragrafo.append(` Vale a sua ${voce.tentativa}ª tentativa, que continua sendo a melhor.`);
  } else if (tentativaAtual > 1) {
    paragrafo.append(' Esta tentativa é o seu novo recorde!');
  }
  return paragrafo;
}

/** A sua posição no ranking geral. */
function fraseGeral({ voce, total }) {
  const paragrafo = criar('p', 'ranking__frase');
  paragrafo.append('Você está em ', criar('strong', '', `${ordinal(voce.posicao)} lugar`),
    ` entre ${total} ${total === 1 ? 'detetive' : 'detetives'}, com ${quantas(voce.casos, 'caso resolvido', 'casos resolvidos')}`
    + `, ${quantas(voce.estrelas, 'estrela', 'estrelas')} e ${tempo(voce.segundos)} de tempo somado.`);
  return paragrafo;
}

/** Quanto falta para passar quem está logo na sua frente. */
function proximo({ voce, linhas }) {
  if (voce.posicao === 1) return criar('p', 'ranking__proximo', 'Ninguém foi mais rápido: você está em 1º lugar!');
  const acima = linhas.get(voce.posicao - 1);
  if (!acima) return null;
  const paragrafo = criar('p', 'ranking__proximo');
  const falta = voce.segundos - acima.segundos;
  if (falta > 0) {
    paragrafo.append(`Para passar ${acima.nome} (${ordinal(acima.posicao)}), você precisa fazer `,
      criar('strong', '', `${duracaoFalada(falta)} a menos`), '.');
  } else if (acima.consultas < voce.consultas) {
    paragrafo.append(`Você empatou no tempo com ${acima.nome} (${ordinal(acima.posicao)}); `
      + 'no empate, fica na frente quem executou menos consultas.');
  } else {
    paragrafo.append(`Você empatou no tempo e nas consultas com ${acima.nome} (${ordinal(acima.posicao)}); `
      + 'aí, fica na frente quem terminou primeiro.');
  }
  return paragrafo;
}

/** As regras do tempo do ranking, embaixo da tabela. */
function regrasEmTexto({ regras, tipo }) {
  const doTempo = `${duracaoFalada(regras.segundosPorDica)} por dica, `
    + `${duracaoFalada(regras.segundosPelaResposta)} pela dica que mostra a resposta e `
    + `${duracaoFalada(regras.segundosPorErro)} por resposta errada`;
  if (tipo === 'geral') {
    return 'Ranking geral: fica na frente quem resolveu mais casos; no empate, quem tem o menor tempo somado. '
      + `Vale a melhor tentativa de cada caso, com o tempo do ranking do caso (o tempo de investigação + ${doTempo}).`;
  }
  return `Tempo do ranking: o tempo de investigação + ${doTempo}. Vale a melhor tentativa de cada um. `
    + 'No empate, fica na frente quem executou menos consultas (as vezes em que a pessoa executou SQL) e, depois, '
    + 'quem terminou primeiro.';
}

/** Desenha o ranking em destino, a partir do que já foi carregado. */
function desenhar(destino, estado) {
  const partes = [];
  if (estado.voce) {
    if (estado.tipo === 'geral') partes.push(fraseGeral(estado));
    else partes.push(frase(estado), proximo(estado));
  }
  if (estado.linhas.size === 0) {
    partes.push(criar('p', 'ranking__vazio', estado.tipo === 'geral'
      ? 'Ninguém resolveu um caso ainda. Seja o primeiro!'
      : 'Ninguém resolveu o caso ainda. Seja o primeiro!'));
  } else {
    partes.push(tabela(estado));
  }
  if (estado.topo < estado.total) {
    const mais = criar('button', 'botao ranking__mais', 'Ver mais colocações');
    mais.type = 'button';
    mais.addEventListener('click', () => verMais(destino, estado, mais));
    partes.push(mais);
  }
  partes.push(criar('p', 'ranking__regras', regrasEmTexto(estado)));
  destino.replaceChildren(...partes.filter(Boolean));
}

const pedirPagina = (estado, depoisDe) => (estado.tipo === 'geral'
  ? api.rankingGeral(depoisDe)
  : api.ranking(depoisDe, estado.caso));

/** Traz as próximas colocações e desenha de novo, deixando o foco no botão. */
async function verMais(destino, estado, botao) {
  botao.disabled = true;
  botao.textContent = 'Carregando…';
  try {
    const dados = await pedirPagina(estado, estado.topo);
    estado.total = dados.total;
    juntar(estado, dados.jogadores);
    desenhar(destino, estado);
    destino.querySelector('.ranking__mais')?.focus();
  } catch {
    botao.disabled = false;
    botao.textContent = 'Não deu para carregar: tentar de novo';
  }
}

/** Busca a primeira página de um ranking e desenha em destino. */
async function carregar(destino, estadoInicial) {
  destino.replaceChildren(criar('p', 'ranking__vazio', 'Carregando o ranking…'));
  destino.setAttribute('aria-busy', 'true');
  try {
    const dados = await pedirPagina(estadoInicial, 0);
    const estado = {
      ...estadoInicial, linhas: new Map(), topo: 0, total: dados.total, voce: dados.voce, regras: dados.regras,
    };
    juntar(estado, dados.jogadores);
    juntar(estado, dados.vizinhos ?? []);
    desenhar(destino, estado);
    return dados;
  } catch {
    destino.replaceChildren(criar('p', 'ranking__vazio', 'Não deu para carregar o ranking agora. Tente de novo daqui a pouco.'));
    return null;
  } finally {
    destino.removeAttribute('aria-busy');
  }
}

/**
 * Busca o ranking de um caso e desenha em destino, avisando enquanto carrega e
 * se der errado. tentativaAtual é a tentativa que acabou de terminar, para dizer
 * se ela é a que vale no ranking. Devolve o que veio do servidor (ou null, se
 * der errado), para quem quiser usar a colocação.
 */
export function carregarRanking(destino, { tentativaAtual, caso = 1 } = {}) {
  return carregar(destino, { tipo: 'caso', caso, tentativaAtual });
}

/** O mesmo, com o ranking geral: todos os casos somados. */
export function carregarRankingGeral(destino) {
  return carregar(destino, { tipo: 'geral' });
}

// ----------------------------------------------------- a janela do ranking

let casosDaJanela = null; // os casos (número e título), para as abas

/** Escolhe uma aba da janela: 0 é o ranking geral; os outros números, os casos. */
function escolherAba(numero) {
  const abas = [...document.querySelectorAll('#abas-ranking .aba')];
  for (const aba of abas) {
    const escolhida = Number(aba.dataset.caso) === numero;
    aba.setAttribute('aria-selected', String(escolhida));
    aba.tabIndex = escolhida ? 0 : -1;
  }
  const caso = casosDaJanela?.find((umCaso) => umCaso.numero === numero);
  document.querySelector('#ranking-publico-sobre').textContent = numero === 0
    ? 'Todos os casos: quem resolveu mais casos, no menor tempo.'
    : `Caso ${numero}${caso ? ` · ${caso.titulo}` : ''}`;
  // cada aba desenha numa caixa nova: se a pessoa trocar de aba antes de carregar, a resposta velha cai fora
  const destino = document.createElement('div');
  destino.className = 'ranking__conteudo';
  document.querySelector('#ranking-publico').replaceChildren(destino);
  if (numero === 0) carregarRankingGeral(destino);
  else carregarRanking(destino, { caso: numero });
}

/**
 * Abre a janela do ranking, na aba do caso pedido (0, ou nada, abre o ranking
 * geral). As abas vêm da lista pública de casos.
 */
export async function abrirJanelaDoRanking({ caso = 0 } = {}) {
  const janela = document.querySelector('#dialogo-ranking');
  if (!janela.open) janela.showModal();
  if (!casosDaJanela) {
    try {
      casosDaJanela = await api.casos();
    } catch {
      casosDaJanela = null; // sem a lista, fica só o ranking geral, e a próxima vez tenta de novo
    }
  }
  const opcoes = [{ numero: 0, rotulo: 'Geral', titulo: 'Ranking geral: todos os casos' },
    ...(casosDaJanela ?? []).map(({ numero, titulo }) => ({ numero, rotulo: `Caso ${numero}`, titulo }))];
  const abas = opcoes.map(({ numero, rotulo, titulo }) => {
    const aba = criar('button', 'aba', rotulo);
    aba.type = 'button';
    aba.setAttribute('role', 'tab');
    aba.setAttribute('aria-controls', 'ranking-publico');
    aba.dataset.caso = numero;
    aba.title = titulo;
    aba.addEventListener('click', () => escolherAba(numero));
    aba.addEventListener('keydown', (evento) => {
      if (evento.key !== 'ArrowRight' && evento.key !== 'ArrowLeft') return;
      const indice = opcoes.findIndex((opcao) => opcao.numero === numero);
      const outra = opcoes[(indice + (evento.key === 'ArrowRight' ? 1 : opcoes.length - 1)) % opcoes.length];
      escolherAba(outra.numero);
      document.querySelector(`#abas-ranking [data-caso="${outra.numero}"]`).focus();
    });
    return aba;
  });
  document.querySelector('#abas-ranking').replaceChildren(...abas);
  escolherAba(opcoes.some(({ numero }) => numero === caso) ? caso : 0);
}
