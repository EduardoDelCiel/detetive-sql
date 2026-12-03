// O terminal SQL: o editor com cores, as sugestões, o botão Executar e o histórico.

import { criarSugestoes } from './autocompletar.js';

const PALAVRAS = new Set(`
  SELECT FROM WHERE AND OR NOT IN IS NULL JOIN INNER LEFT RIGHT FULL OUTER CROSS ON USING AS
  GROUP BY ORDER HAVING LIMIT OFFSET DISTINCT BETWEEN LIKE ILIKE CASE WHEN THEN ELSE END WITH
  UNION ALL EXCEPT INTERSECT EXISTS ASC DESC CAST TRUE FALSE INTERVAL DATE TIME TIMESTAMP VALUES
  TABLE COUNT SUM AVG MIN MAX EXTRACT COALESCE OVER PARTITION ROW_NUMBER LAG`.trim().split(/\s+/));

// Comentário, texto entre aspas simples, nome entre aspas duplas, número, palavra ou qualquer outro caractere
const PEDACOS = /(--[^\n]*)|('(?:[^']|'')*'?)|("(?:[^"]|"")*"?)|(\b\d+(?:\.\d+)?\b)|([\p{L}_][\p{L}\p{N}_]*)|([\s\S])/gu;

const CHAVE_HISTORICO = 'detetive-sql:historico';
const TAMANHO_DO_HISTORICO = 10;

function escapar(texto) {
  return texto.replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;');
}

/** O SQL em HTML com cores. Todo texto é escapado: nada do que o jogador digita vira HTML. */
export function realcar(sql) {
  let html = '';
  for (const [texto, comentario, textoSql, nome, numero, palavra] of sql.matchAll(PEDACOS)) {
    const seguro = escapar(texto);
    if (comentario) html += `<span class="sql-comentario">${seguro}</span>`;
    else if (textoSql) html += `<span class="sql-texto">${seguro}</span>`;
    else if (nome) html += `<span class="sql-nome">${seguro}</span>`;
    else if (numero) html += `<span class="sql-numero">${seguro}</span>`;
    else if (palavra && PALAVRAS.has(palavra.toUpperCase())) html += `<span class="sql-palavra">${seguro}</span>`;
    else html += seguro;
  }
  return html + '\n';   // a quebra final deixa a cópia colorida com a mesma altura do editor
}

function lerHistorico() {
  try {
    return JSON.parse(localStorage.getItem(CHAVE_HISTORICO)) ?? [];
  } catch {
    return [];
  }
}

function guardarHistorico(historico) {
  try {
    localStorage.setItem(CHAVE_HISTORICO, JSON.stringify(historico));
  } catch {
    // sem armazenamento local, o histórico vale só nesta aba
  }
}

/**
 * Liga o editor da página. aoExecutar recebe o SQL e devolve uma Promise;
 * enquanto ela não termina, o botão Executar fica desligado.
 */
export function criarTerminal({ aoExecutar }) {
  const campo = document.querySelector('#sql');
  const realce = document.querySelector('#realce');
  const editor = document.querySelector('.editor');
  const botao = document.querySelector('#botao-executar');
  const caixaDoHistorico = document.querySelector('#historico');
  const listaDoHistorico = document.querySelector('#lista-historico');
  let historico = lerHistorico();

  function atualizarRealce() {
    realce.innerHTML = realcar(campo.value);
    realce.scrollTop = campo.scrollTop;
  }

  /**
   * Onde está o cursor dentro do editor. A cópia colorida tem as mesmas medidas
   * do texto: por um instante ela recebe um marcador no lugar do cursor, e
   * depois volta a ser a cópia colorida.
   */
  function medirCursor() {
    const posicao = campo.selectionStart;
    const marcador = document.createElement('span');
    marcador.textContent = '​';
    realce.replaceChildren(campo.value.slice(0, posicao), marcador, `${campo.value.slice(posicao)}\n`);
    realce.scrollTop = campo.scrollTop;
    const cursor = marcador.getBoundingClientRect();
    const caixa = editor.getBoundingClientRect();
    atualizarRealce();
    return { x: cursor.left - caixa.left, y: cursor.bottom - caixa.top };
  }

  /** Troca um trecho do texto como se o jogador tivesse digitado: o Ctrl+Z continua valendo. */
  function substituir(inicio, fim, texto) {
    campo.focus();
    campo.setSelectionRange(inicio, fim);
    if (!document.execCommand('insertText', false, texto)) {
      campo.setRangeText(texto, inicio, fim, 'end');
      atualizarRealce();
    }
  }

  const sugestoes = criarSugestoes({
    campo, editor, lista: document.querySelector('#sugestoes'), medirCursor, substituir,
  });

  function escrever(sql) {
    campo.value = sql;
    sugestoes.fechar();
    atualizarRealce();
  }

  /** Põe o texto onde está o cursor, como quem digita. */
  function inserir(texto) {
    const { selectionStart: inicio, selectionEnd: fim, value } = campo;
    campo.value = value.slice(0, inicio) + texto + value.slice(fim);
    campo.selectionStart = campo.selectionEnd = inicio + texto.length;
    atualizarRealce();
    campo.focus();
  }

  function lembrar(sql) {
    historico = [sql, ...historico.filter((anterior) => anterior !== sql)].slice(0, TAMANHO_DO_HISTORICO);
    guardarHistorico(historico);
    desenharHistorico();
  }

  function desenharHistorico() {
    caixaDoHistorico.hidden = historico.length === 0;
    listaDoHistorico.replaceChildren(...historico.map((sql) => {
      const item = document.createElement('li');
      const opcao = document.createElement('button');
      opcao.type = 'button';
      opcao.textContent = sql.replace(/\s+/g, ' ');
      opcao.title = sql;
      opcao.addEventListener('click', () => {
        escrever(sql);
        caixaDoHistorico.open = false;
        campo.focus();
      });
      item.append(opcao);
      return item;
    }));
  }

  async function executar() {
    const sql = campo.value.trim();
    if (!sql || botao.disabled) return;
    botao.disabled = true;
    lembrar(sql);
    try {
      await aoExecutar(sql);
    } finally {
      botao.disabled = false;
    }
  }

  campo.addEventListener('input', () => {
    atualizarRealce();
    sugestoes.atualizar();
  });
  campo.addEventListener('scroll', () => {
    realce.scrollTop = campo.scrollTop;
  });
  campo.addEventListener('keydown', (evento) => {
    // As sugestões abertas ficam com as setas, o Enter, o Tab e o Esc
    if (sugestoes.teclado(evento)) {
      evento.preventDefault();
      evento.stopPropagation();
      return;
    }
    if ((evento.ctrlKey || evento.metaKey) && evento.key === 'Enter') {
      evento.preventDefault();
      executar();
    }
  });
  botao.addEventListener('click', executar);
  document.querySelector('#botao-limpar').addEventListener('click', () => {
    escrever('');
    campo.focus();
  });

  atualizarRealce();
  desenharHistorico();
  return {
    escrever,
    inserir,
    executar,
    vazio: () => campo.value.trim() === '',
    definirTabelas: sugestoes.definirTabelas,
  };
}
