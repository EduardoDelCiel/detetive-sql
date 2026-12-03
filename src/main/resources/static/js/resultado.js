// O painel de resultado: a tabela com os registros ou o alerta de erro.
// Tudo entra como texto (textContent): nada que venha do banco vira HTML.

const area = document.querySelector('#area-resultado');
const resumo = document.querySelector('#resumo-resultado');

function paragrafo(classe, texto) {
  const elemento = document.createElement('p');
  elemento.className = classe;
  elemento.textContent = texto;
  return elemento;
}

export function mostrarCarregando() {
  resumo.textContent = 'Executando…';
  area.setAttribute('aria-busy', 'true');
}

/** Um trecho de SQL dentro de um texto. */
function codigo(texto) {
  const elemento = document.createElement('code');
  elemento.textContent = texto;
  return elemento;
}

/** Uma comparação com NULL feita com sinal, como "devolucao = NULL": nunca acha nada. */
const COMPARACAO_COM_NULL = /(<>|!=|=)\s*NULL\b/i;
/** Um NOT IN com uma consulta dentro: se ela devolve algum NULL, o NOT IN não acha ninguém. */
const NOT_IN_COM_CONSULTA = /\bNOT\s+IN\s*\(\s*SELECT\b/i;

/**
 * Quando nada volta, quase sempre é um texto escrito diferente do banco: sem
 * acento, com outra maiúscula ou com um espaço a mais. A dica diz como conferir.
 * Se a consulta compara com NULL usando um sinal, a dica explica o IS NULL; se
 * usa NOT IN com uma consulta dentro, explica o NULL na lista e o NOT EXISTS.
 */
function dicaDoResultadoVazio(sql) {
  const dica = document.createElement('p');
  dica.className = 'vazio__dica';
  const comparacao = COMPARACAO_COM_NULL.exec(sql ?? '');
  if (comparacao) {
    const sinal = comparacao[1];
    dica.append('Nada é igual a ', codigo('NULL'), ', nem diferente dele: ', codigo('NULL'),
      ' é o valor que não se sabe, e o ', codigo(`${sinal} NULL`), ' nunca acha nada. Use ',
      codigo(sinal === '=' ? 'coluna IS NULL' : 'coluna IS NOT NULL'), '.');
    return dica;
  }
  if (NOT_IN_COM_CONSULTA.test(sql ?? '')) {
    dica.append('Se a consulta de dentro do ', codigo('NOT IN'), ' devolve algum ', codigo('NULL'),
      ', ele não acha ninguém: ', codigo('NULL'), ' é o valor que não se sabe, e ninguém pode garantir que é diferente dele. Use ',
      codigo('NOT EXISTS'), ', ou tire o vazio da lista com ', codigo('WHERE coluna IS NOT NULL'), '.');
    return dica;
  }
  dica.append('Confira se os textos estão escritos igual ao banco, com acento e maiúsculas: ',
    codigo("'São Paulo'"), ' não é igual a ', codigo("'sao paulo'"), '. Para ver como estão escritos, use ',
    codigo('SELECT DISTINCT coluna FROM tabela'), '. Para achar um pedaço do texto, use ',
    codigo("coluna ILIKE '%pedaço%'"), '.');
  return dica;
}

/**
 * Mostra os registros numa tabela. aoEscolherValor recebe o valor da célula
 * que o jogador tocar, para anotar na conclusão. O sql é a consulta que deu o
 * resultado: serve para escolher a dica quando nada volta.
 */
export function mostrarResultado({ colunas, linhas, cortado }, milissegundos, aoEscolherValor, sql) {
  area.removeAttribute('aria-busy');
  const quantidade = `${linhas.length} ${linhas.length === 1 ? 'registro' : 'registros'}`;
  resumo.textContent = `${quantidade}${cortado ? ' (cortado)' : ''} · ${milissegundos} ms`;
  if (linhas.length === 0) {
    area.replaceChildren(paragrafo('vazio', 'Nenhum registro encontrado.'), dicaDoResultadoVazio(sql));
    return;
  }

  const tabela = document.createElement('table');
  tabela.className = 'tabela';
  const cabecalho = tabela.createTHead().insertRow();
  for (const nome of colunas) {
    const coluna = document.createElement('th');
    coluna.scope = 'col';
    coluna.textContent = nome;
    cabecalho.append(coluna);
  }
  const corpo = tabela.createTBody();
  for (const linha of linhas) {
    const registro = corpo.insertRow();
    for (const valor of linha) {
      const celula = registro.insertCell();
      if (valor === null) {
        celula.textContent = 'NULL';
        celula.className = 'nulo';
        continue;
      }
      celula.textContent = String(valor);
      if (typeof valor === 'number') celula.classList.add('numero');
      if (String(valor).length > 40) celula.classList.add('longo');
    }
  }
  corpo.title = 'Toque numa célula para anotar o valor na conclusão';
  corpo.addEventListener('click', (evento) => {
    const celula = evento.target.closest('td');
    if (!celula || celula.classList.contains('nulo')) return;
    aoEscolherValor(celula.textContent);
    celula.classList.remove('anotada');
    void celula.offsetWidth; // tirar e pôr a classe de novo reinicia o brilho
    celula.classList.add('anotada');
  });

  const partes = cortado
    ? [paragrafo('corte', `Mostrando só os primeiros ${linhas.length} registros. Use WHERE ou LIMIT para chegar ao que importa.`), tabela]
    : [tabela];
  area.replaceChildren(...partes);
  area.scrollTop = 0;
  area.scrollLeft = 0;
}

/** Volta o painel ao começo, sem resultado, como numa investigação nova. */
export function limparResultado() {
  area.removeAttribute('aria-busy');
  resumo.textContent = '';
  area.replaceChildren(paragrafo('vazio', 'Execute uma consulta para ver os registros aqui.'));
}

export function mostrarErro(mensagem) {
  area.removeAttribute('aria-busy');
  resumo.textContent = 'Consulta recusada';
  const alerta = document.createElement('div');
  alerta.className = 'alerta';
  alerta.setAttribute('role', 'alert');
  const titulo = document.createElement('strong');
  titulo.textContent = 'Erro na consulta';
  alerta.append(titulo, paragrafo('alerta__texto', mensagem));
  area.replaceChildren(alerta);
}
