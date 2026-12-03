// O autocomplete do terminal: enquanto o jogador digita, sugere comandos do
// SQL, as tabelas liberadas na fase e as colunas delas. Depois de um apelido
// com ponto (como "p."), sugere só as colunas daquela tabela. Setas escolhem,
// Enter ou Tab colocam no terminal, Esc fecha.

const COMANDOS = [
  'SELECT', 'FROM', 'WHERE', 'AND', 'OR', 'NOT', 'AS', 'DISTINCT',
  'JOIN', 'LEFT JOIN', 'ON', 'IN', 'BETWEEN', 'LIKE', 'ILIKE', 'IS NULL', 'IS NOT NULL', 'EXISTS', 'NOT EXISTS',
  'GROUP BY', 'ORDER BY', 'HAVING', 'LIMIT', 'ASC', 'DESC',
  'COUNT(*)', 'COUNT(DISTINCT', 'SUM(', 'AVG(', 'MIN(', 'MAX(',
  'ROW_NUMBER()', 'LAG(', 'OVER (', 'PARTITION BY', 'INTERVAL',
  'WITH', 'UNION', 'UNION ALL', 'EXCEPT', 'INTERSECT', 'CASE', 'WHEN', 'THEN', 'ELSE', 'END', 'NULL',
];

// Palavras que podem vir depois do nome de uma tabela sem serem apelido dela
const NAO_SAO_APELIDO = new Set(`
  WHERE JOIN INNER LEFT RIGHT FULL CROSS NATURAL ON USING GROUP ORDER LIMIT OFFSET
  HAVING UNION EXCEPT INTERSECT WINDOW FETCH FOR AS`.trim().split(/\s+/));

const MAXIMO_DE_SUGESTOES = 8;
const PALAVRA_ANTES_DO_CURSOR = /(?:([\p{L}_][\p{L}\p{N}_]*)\.)?([\p{L}_][\p{L}\p{N}_]*)?$/u;
const RESTO_DA_PALAVRA = /^[\p{L}\p{N}_]*/u;

/** Se o cursor está dentro de um texto entre aspas ou de um comentário: ali não há sugestão. */
function dentroDeTextoOuComentario(antes) {
  let dentro = null;
  for (let i = 0; i < antes.length; i += 1) {
    const letra = antes[i];
    if (dentro === '--') {
      if (letra === '\n') dentro = null;
    } else if (dentro === '/*') {
      if (letra === '*' && antes[i + 1] === '/') {
        dentro = null;
        i += 1;
      }
    } else if (dentro) {
      if (letra === dentro) dentro = null;
    } else if (letra === "'" || letra === '"') {
      dentro = letra;
    } else if (antes.startsWith('--', i) || antes.startsWith('/*', i)) {
      dentro = antes.slice(i, i + 2);
      i += 1;
    }
  }
  return dentro !== null;
}

/** "FROM acessos a" e "JOIN pessoas AS p" viram a → acessos e p → pessoas. A própria tabela também vale. */
function tabelasPorApelido(sql, tabelas) {
  const porNome = new Map(tabelas.map((tabela) => [tabela.nome.toLowerCase(), tabela]));
  const apelidos = new Map(porNome);
  const padrao = /\b(?:from|join)\s+([\p{L}_][\p{L}\p{N}_]*)(?:\s+(?:as\s+)?([\p{L}_][\p{L}\p{N}_]*))?/giu;
  for (const [, nome, apelido] of sql.matchAll(padrao)) {
    const tabela = porNome.get(nome.toLowerCase());
    if (tabela && apelido && !NAO_SAO_APELIDO.has(apelido.toUpperCase())) apelidos.set(apelido.toLowerCase(), tabela);
  }
  return apelidos;
}

/** A última palavra-chave antes do cursor, para saber o que sugerir primeiro. */
function contexto(antes) {
  const chaves = [...antes.matchAll(/\b(select|from|join|where|on|and|or|by|having)\b/gi)];
  return chaves.at(-1)?.[1].toLowerCase() ?? null;
}

/**
 * As sugestões para o texto e a posição do cursor. Devolve o trecho que a
 * escolha vai substituir (inicio e fim) e as opções, ou null se não há o que
 * sugerir.
 */
export function sugerir(sql, cursor, tabelas) {
  const antes = sql.slice(0, cursor);
  if (dentroDeTextoOuComentario(antes)) return null;
  const [, qualificador, digitado = ''] = antes.match(PALAVRA_ANTES_DO_CURSOR);
  if (!qualificador && !digitado) return null;
  const prefixo = digitado.toLowerCase();
  const combina = (texto) => texto.toLowerCase().startsWith(prefixo) && texto.toLowerCase() !== prefixo;

  let opcoes;
  if (qualificador) {
    const tabela = tabelasPorApelido(sql, tabelas).get(qualificador.toLowerCase());
    if (!tabela) return null;
    opcoes = tabela.colunas
      .filter((coluna) => combina(coluna.nome))
      .map((coluna) => ({ texto: coluna.nome, detalhe: `coluna de ${tabela.nome}` }));
  } else {
    const colunas = new Map();
    for (const tabela of tabelas) {
      for (const coluna of tabela.colunas) {
        colunas.set(coluna.nome, [...(colunas.get(coluna.nome) ?? []), tabela.nome]);
      }
    }
    const deTabelas = tabelas.filter((tabela) => combina(tabela.nome))
      .map((tabela) => ({ texto: tabela.nome, detalhe: 'tabela' }));
    const deColunas = [...colunas].filter(([nome]) => combina(nome))
      .map(([nome, donas]) => ({ texto: nome, detalhe: `coluna de ${donas.join(', ')}` }));
    const deComandos = COMANDOS.filter(combina).map((comando) => ({ texto: comando, detalhe: 'comando', comando: true }));
    const onde = contexto(antes);
    if (onde === 'from' || onde === 'join') opcoes = [...deTabelas, ...deComandos, ...deColunas];
    else if (onde === null) opcoes = [...deComandos, ...deTabelas, ...deColunas];
    else opcoes = [...deColunas, ...deTabelas, ...deComandos];
  }
  if (opcoes.length === 0) return null;
  const resto = sql.slice(cursor).match(RESTO_DA_PALAVRA)[0];
  return { inicio: cursor - digitado.length, fim: cursor + resto.length, opcoes: opcoes.slice(0, MAXIMO_DE_SUGESTOES) };
}

/**
 * Liga a lista de sugestões ao editor. medirCursor devolve a posição do cursor
 * dentro do editor ({ x, y }); substituir troca um trecho do texto e põe o
 * cursor no fim do que entrou.
 */
export function criarSugestoes({ campo, editor, lista, medirCursor, substituir }) {
  let tabelas = [];
  let atual = null;
  let escolhida = 0;

  function fechar() {
    atual = null;
    lista.hidden = true;
    campo.removeAttribute('aria-activedescendant');
  }

  function desenhar() {
    lista.replaceChildren(...atual.opcoes.map((opcao, indice) => {
      const item = document.createElement('li');
      item.id = `sugestao-${indice}`;
      item.className = 'sugestao';
      item.setAttribute('role', 'option');
      item.setAttribute('aria-selected', String(indice === escolhida));
      const texto = document.createElement('span');
      texto.className = 'sugestao__texto';
      texto.textContent = opcao.texto;
      const detalhe = document.createElement('span');
      detalhe.className = 'sugestao__detalhe';
      detalhe.textContent = opcao.detalhe;
      item.append(texto, detalhe);
      // mousedown, e não click: o editor não perde o foco
      item.addEventListener('mousedown', (evento) => {
        evento.preventDefault();
        escolher(indice);
      });
      return item;
    }));
    campo.setAttribute('aria-activedescendant', `sugestao-${escolhida}`);
    lista.querySelector('[aria-selected="true"]')?.scrollIntoView({ block: 'nearest' });
  }

  function posicionar() {
    lista.hidden = false;
    const { x, y } = medirCursor();
    const largura = lista.offsetWidth;
    lista.style.left = `${Math.max(4, Math.min(x, editor.clientWidth - largura - 4))}px`;
    lista.style.top = `${Math.min(Math.max(y + 4, 4), editor.clientHeight)}px`;
  }

  function atualizar() {
    if (document.activeElement !== campo || campo.selectionStart !== campo.selectionEnd) {
      fechar();
      return;
    }
    const proximas = sugerir(campo.value, campo.selectionStart, tabelas);
    if (!proximas) {
      fechar();
      return;
    }
    atual = proximas;
    escolhida = 0;
    desenhar();
    posicionar();
  }

  function escolher(indice) {
    const { inicio, fim, opcoes } = atual;
    const opcao = opcoes[indice];
    const depois = campo.value.slice(fim);
    const espaco = opcao.comando && !opcao.texto.endsWith('(') && !/^\s/.test(depois) ? ' ' : '';
    substituir(inicio, fim, opcao.texto + espaco);
    fechar();
  }

  /** Recebe as teclas do editor primeiro. Devolve true se a tecla era para as sugestões. */
  function teclado(evento) {
    if (!atual) return false;
    if (['ArrowLeft', 'ArrowRight', 'Home', 'End', 'PageUp', 'PageDown'].includes(evento.key)) {
      fechar();
      return false;
    }
    if (evento.key === 'ArrowDown' || evento.key === 'ArrowUp') {
      const passo = evento.key === 'ArrowDown' ? 1 : -1;
      escolhida = (escolhida + passo + atual.opcoes.length) % atual.opcoes.length;
      desenhar();
      return true;
    }
    if ((evento.key === 'Enter' && !evento.ctrlKey && !evento.metaKey && !evento.shiftKey) || evento.key === 'Tab') {
      escolher(escolhida);
      return true;
    }
    if (evento.key === 'Escape') {
      fechar();
      return true;
    }
    if (evento.key === 'Enter') fechar();
    return false;
  }

  campo.addEventListener('blur', fechar);
  campo.addEventListener('scroll', fechar);
  campo.addEventListener('click', fechar);

  return {
    atualizar,
    teclado,
    fechar,
    /** As tabelas da fase atual, com as colunas, como vêm de GET /fases/atual. */
    definirTabelas(novas) {
      tabelas = novas ?? [];
      fechar();
    },
  };
}
