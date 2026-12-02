// O ranking: as primeiras colocações, a linha de quem está jogando em
// destaque e as regras do tempo. Tudo entra como texto: o nome de cada agente
// foi digitado por quem jogou e nunca vira HTML.

import { api } from './api.js';
import { formatarDuracao } from './dossie.js';

function criar(tag, classe, texto) {
  const elemento = document.createElement(tag);
  if (classe) elemento.className = classe;
  if (texto !== undefined) elemento.textContent = texto;
  return elemento;
}

/** 60 vira "1 min"; 90 vira "90 s". */
const duracaoCurta = (segundos) => (segundos % 60 === 0 ? `${segundos / 60} min` : `${segundos} s`);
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
    celulaDoTempo.title = `Tempo real ${tempo(colocacao.segundosReais)}; dicas e erros somaram ${duracaoCurta(somado)}`;
    celulaDoTempo.append(criar('small', 'ranking__somado', `+${duracaoCurta(somado)} de dicas e erros`));
  }
  registro.append(posicao, nome, celulaDoTempo,
    criar('td', 'numero ranking__coluna-extra', String(colocacao.consultas)),
    criar('td', 'numero ranking__coluna-extra', String(colocacao.dicas)));
  return registro;
}

function tabela(jogadores, voce) {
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
  for (const colocacao of jogadores) corpo.append(linha(colocacao, colocacao.posicao === voce?.posicao));
  // quem está fora da lista também vê a sua linha, depois de um "…"
  if (voce && !jogadores.some((colocacao) => colocacao.posicao === voce.posicao)) {
    const separador = corpo.insertRow();
    separador.className = 'ranking__separador';
    const reticencias = criar('td', '', '…');
    reticencias.colSpan = 5;
    separador.append(reticencias);
    corpo.append(linha(voce, true));
  }
  const rolagem = criar('div', 'ranking__rolagem');
  rolagem.append(quadro);
  return rolagem;
}

/** Desenha o ranking que veio de GET /ranking dentro de destino. */
export function desenharRanking(destino, { jogadores, total, voce, regras }) {
  const partes = [];
  if (voce) {
    const frase = criar('p', 'ranking__frase');
    frase.append('Você ficou em ', criar('strong', '', `${ordinal(voce.posicao)} lugar`),
      ` entre ${total} ${total === 1 ? 'detetive' : 'detetives'}.`);
    const somado = voce.segundos - voce.segundosReais;
    if (somado > 0) {
      frase.append(` Seu tempo no ranking é ${tempo(voce.segundos)}: ${tempo(voce.segundosReais)} de investigação`
        + ` + ${duracaoCurta(somado)} de dicas e erros.`);
    }
    partes.push(frase);
  }
  partes.push(jogadores.length === 0
    ? criar('p', 'ranking__vazio', 'Ninguém resolveu o caso ainda. Seja o primeiro!')
    : tabela(jogadores, voce));
  partes.push(criar('p', 'ranking__regras',
    `Tempo do ranking: o tempo de investigação + ${duracaoCurta(regras.segundosPorDica)} por dica, `
    + `${duracaoCurta(regras.segundosPelaResposta)} pela dica que mostra a resposta e `
    + `${duracaoCurta(regras.segundosPorErro)} por resposta errada. No empate, fica na frente quem executou `
    + 'menos consultas (as vezes em que a pessoa executou SQL).'));
  destino.replaceChildren(...partes);
}

/** Busca o ranking e desenha em destino, avisando enquanto carrega e se der errado. */
export async function carregarRanking(destino) {
  destino.replaceChildren(criar('p', 'ranking__vazio', 'Carregando o ranking…'));
  destino.setAttribute('aria-busy', 'true');
  try {
    desenharRanking(destino, await api.ranking());
  } catch {
    destino.replaceChildren(criar('p', 'ranking__vazio', 'Não deu para carregar o ranking agora. Tente de novo daqui a pouco.'));
  } finally {
    destino.removeAttribute('aria-busy');
  }
}
