// O ranking: a sua posição, as primeiras colocações, quem está logo antes e logo
// depois de você e as regras do tempo. A lista não tem fim: o botão "Ver mais
// colocações" traz as próximas. Tudo entra como texto: o nome de cada agente foi
// digitado por quem jogou e nunca vira HTML.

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

function linha(colocacao, ehVoce) {
  const registro = document.createElement('tr');
  if (ehVoce) {
    registro.className = 'ranking__voce';
    registro.setAttribute('aria-current', 'true');
  }
  const posicao = criar('td', 'ranking__posicao');
  posicao.append(criar('span', `ranking__medalha ranking__medalha--${Math.min(colocacao.posicao, 4)}`, ordinal(colocacao.posicao)));
  const nome = criar('td', 'ranking__nome', colocacao.nome);
  if (ehVoce) nome.append(criar('small', 'ranking__marca', ' (você)'));
  // no celular, as consultas e as dicas aparecem aqui, embaixo do nome, no lugar das colunas
  nome.append(criar('small', 'ranking__detalhes',
    `${quantas(colocacao.consultas, 'consulta', 'consultas')} · ${quantas(colocacao.dicas, 'dica', 'dicas')}`));
  const celulaDoTempo = criar('td', 'ranking__tempo', tempo(colocacao.segundos));
  const somado = colocacao.segundos - colocacao.segundosReais;
  if (somado > 0) {
    celulaDoTempo.title = `Tempo real ${tempo(colocacao.segundosReais)}; dicas e erros somaram ${duracaoFalada(somado)}`;
    celulaDoTempo.append(criar('small', 'ranking__somado', `+${duracaoFalada(somado)} de dicas e erros`));
  }
  if (colocacao.tentativa > 1) {
    celulaDoTempo.append(criar('small', 'ranking__tentativa', `na ${colocacao.tentativa}ª tentativa`));
  }
  registro.append(posicao, nome, celulaDoTempo,
    criar('td', 'numero ranking__coluna-extra', String(colocacao.consultas)),
    criar('td', 'numero ranking__coluna-extra', String(colocacao.dicas)));
  return registro;
}

/** Uma linha com "…": entre ela e a de cima, há colocações que não estão na lista. */
function separador() {
  const registro = document.createElement('tr');
  registro.className = 'ranking__separador';
  const reticencias = criar('td', '', '…');
  reticencias.colSpan = 5;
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

function tabela({ linhas, topo, total, voce }) {
  const quadro = criar('table', 'ranking__tabela');
  const cabecalho = quadro.createTHead().insertRow();
  for (const [titulo, classe, explicacao] of [
    ['#', '', 'Posição'],
    ['Agente', '', 'Nome de detetive'],
    ['Tempo', '', 'Tempo no ranking: o tempo de investigação mais o que as dicas e os erros somam'],
    ['Consultas', 'numero ranking__coluna-extra', 'Quantas vezes a pessoa executou SQL'],
    ['Dicas', 'numero ranking__coluna-extra', 'Quantas dicas a pessoa abriu'],
  ]) {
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
    if (colocacao.posicao > anterior + 1) corpo.append(separador());
    corpo.append(linha(colocacao, ehVoce(colocacao)));
    anterior = colocacao.posicao;
  }
  if (anterior < total) corpo.append(separador());
  const rolagem = criar('div', 'ranking__rolagem');
  rolagem.append(quadro);
  return rolagem;
}

/** A sua posição e o seu tempo no ranking. */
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
  } else {
    paragrafo.append(`Você empatou no tempo com ${acima.nome} (${ordinal(acima.posicao)}); `
      + 'no empate, fica na frente quem executou menos consultas.');
  }
  return paragrafo;
}

/** Desenha o ranking em destino, a partir do que já foi carregado. */
function desenhar(destino, estado) {
  const partes = [];
  if (estado.voce) partes.push(frase(estado), proximo(estado));
  if (estado.linhas.size === 0) {
    partes.push(criar('p', 'ranking__vazio', 'Ninguém resolveu o caso ainda. Seja o primeiro!'));
  } else {
    partes.push(tabela(estado));
  }
  if (estado.topo < estado.total) {
    const mais = criar('button', 'botao ranking__mais', 'Ver mais colocações');
    mais.type = 'button';
    mais.addEventListener('click', () => verMais(destino, estado, mais));
    partes.push(mais);
  }
  const { regras } = estado;
  partes.push(criar('p', 'ranking__regras',
    `Tempo do ranking: o tempo de investigação + ${duracaoFalada(regras.segundosPorDica)} por dica, `
    + `${duracaoFalada(regras.segundosPelaResposta)} pela dica que mostra a resposta e `
    + `${duracaoFalada(regras.segundosPorErro)} por resposta errada. Vale a melhor tentativa de cada um. `
    + 'No empate, fica na frente quem executou menos consultas (as vezes em que a pessoa executou SQL).'));
  destino.replaceChildren(...partes.filter(Boolean));
}

/** Traz as próximas colocações e desenha de novo, deixando o foco no botão. */
async function verMais(destino, estado, botao) {
  botao.disabled = true;
  botao.textContent = 'Carregando…';
  try {
    const dados = await api.ranking(estado.topo, estado.caso);
    estado.total = dados.total;
    juntar(estado, dados.jogadores);
    desenhar(destino, estado);
    destino.querySelector('.ranking__mais')?.focus();
  } catch {
    botao.disabled = false;
    botao.textContent = 'Não deu para carregar: tentar de novo';
  }
}

/**
 * Busca o ranking e desenha em destino, avisando enquanto carrega e se der
 * errado. tentativaAtual é a tentativa que acabou de terminar, para dizer se ela
 * é a que vale no ranking. Devolve o que veio do servidor (ou null, se der
 * errado), para quem quiser usar a colocação.
 */
export async function carregarRanking(destino, { tentativaAtual, caso = 1 } = {}) {
  destino.replaceChildren(criar('p', 'ranking__vazio', 'Carregando o ranking…'));
  destino.setAttribute('aria-busy', 'true');
  try {
    const dados = await api.ranking(0, caso);
    const estado = {
      linhas: new Map(), topo: 0, total: dados.total, voce: dados.voce, regras: dados.regras, tentativaAtual, caso,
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
