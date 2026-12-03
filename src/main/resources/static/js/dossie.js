// O dossiê da fase (a pista e os arquivos liberados), a trilha das fases no
// HUD e a tela de caso encerrado. Tudo entra como texto, nunca como HTML.

const $ = (seletor) => document.querySelector(seletor);

const ESTADOS = { concluida: 'concluída', atual: 'em investigação', bloqueada: 'bloqueada' };
const ICONES_DA_TRILHA = { concluida: 'icone-check', atual: 'icone-lupa', bloqueada: 'icone-cadeado' };
// O tipo de cada coluna em português simples; o tipo do banco fica na dica do botão
const TIPOS_SIMPLES = [
  [/^(smallint|integer|bigint|numeric|decimal|real|double precision)/, 'número'],
  [/^(character varying|varchar|character|char|text)/, 'texto'],
  [/^timestamp/, 'data e hora'],
  [/^date$/, 'data'],
  [/^boolean$/, 'sim ou não'],
];

const tipoSimples = (tipo) => TIPOS_SIMPLES.find(([padrao]) => padrao.test(tipo))?.[1] ?? tipo;

/** Um dos ícones desenhados no começo do index.html. */
export function icone(nome) {
  const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
  svg.setAttribute('class', 'icone');
  svg.setAttribute('aria-hidden', 'true');
  const uso = document.createElementNS('http://www.w3.org/2000/svg', 'use');
  uso.setAttribute('href', `#${nome}`);
  svg.append(uso);
  return svg;
}

/** O texto em parágrafos: cada linha em branco separa um parágrafo do outro. */
export function paragrafos(texto) {
  return texto.split(/\n\s*\n/).map((trecho) => {
    const paragrafo = document.createElement('p');
    paragrafo.textContent = trecho.trim();
    return paragrafo;
  });
}

/**
 * Desenha as fases do caso no HUD. trilha são as fases (a ordem e o conceito de
 * SQL de cada uma); atual é a fase em investigação, ou uma a mais que a última
 * quando o caso terminou.
 */
export function desenharTrilha(atual, trilha = []) {
  $('#trilha').replaceChildren(...trilha.map(({ ordem: numero, conceito }) => {
    const estado = numero < atual ? 'concluida' : numero === atual ? 'atual' : 'bloqueada';
    const item = document.createElement('li');
    item.dataset.estado = estado;
    item.setAttribute('aria-label', `Fase ${numero}, ${conceito}: ${ESTADOS[estado]}`);
    if (estado === 'atual') item.setAttribute('aria-current', 'step');
    const rotulo = document.createElement('b');
    rotulo.append(String(numero).padStart(2, '0'), icone(ICONES_DA_TRILHA[estado]));
    const nome = document.createElement('span');
    nome.textContent = conceito;
    item.append(rotulo, nome);
    return item;
  }));
}

/** Mostra a pista e os arquivos da fase. aoInserir recebe um nome de tabela ou coluna. */
export function mostrarFase(fase, aoInserir) {
  // Cada fase tem o seu papel (tema.css); quando a fase muda, o papel novo cai na mesa
  const papel = $('.dossie');
  if (papel.dataset.fase !== String(fase.numero)) {
    papel.dataset.fase = fase.numero;
    papel.classList.remove('dossie--nova');
    void papel.offsetWidth; // tirar e pôr a classe de novo reinicia a animação
    papel.classList.add('dossie--nova');
  }
  $('#numero-fase').textContent = fase.numero;
  const selo = $('#conceito-fase');
  selo.textContent = `SQL · ${fase.conceito}`;
  selo.hidden = false;
  $('#titulo-fase').textContent = fase.titulo;
  $('#pista').replaceChildren(...paragrafos(fase.pista).map((paragrafo) => {
    if (paragrafo.textContent.startsWith('Dica:')) paragrafo.className = 'pista__dica';
    return paragrafo;
  }));
  desenharTrilha(fase.numero, fase.trilha);
  desenharArquivos(fase.tabelas, aoInserir);
}

function desenharArquivos(tabelas, aoInserir) {
  $('#contagem-arquivos').textContent = `(${tabelas.length})`;
  $('#esquema').replaceChildren(...tabelas.map((tabela) => {
    const arquivo = document.createElement('article');
    arquivo.className = 'tabela-esquema';
    const nome = botaoQueInsere(tabela.nome, 'inserir inserir--tabela', aoInserir);
    nome.prepend(icone('icone-tabela'));
    arquivo.append(nome);
    if (tabela.descricao) {
      const descricao = document.createElement('p');
      descricao.className = 'tabela-esquema__descricao';
      descricao.textContent = tabela.descricao;
      arquivo.append(descricao);
    }
    // As colunas lado a lado, em etiquetas que colocam o nome no terminal
    const colunas = document.createElement('ul');
    colunas.className = 'colunas';
    for (const coluna of tabela.colunas) {
      const item = document.createElement('li');
      const botao = botaoQueInsere(coluna.nome, 'coluna', aoInserir);
      const tipo = document.createElement('small');
      tipo.textContent = tipoSimples(coluna.tipo);
      botao.append(tipo);
      botao.title = `Colocar "${coluna.nome}" no terminal (tipo ${coluna.tipo})`;
      item.append(botao);
      colunas.append(item);
    }
    arquivo.append(colunas);
    // O que significam os valores de algumas colunas
    for (const coluna of tabela.colunas.filter(({ descricao }) => descricao)) {
      const nota = document.createElement('p');
      nota.className = 'coluna__nota';
      const nome = document.createElement('code');
      nome.textContent = coluna.nome;
      nota.append(nome, `: ${coluna.descricao}`);
      arquivo.append(nota);
    }
    return arquivo;
  }));
}

function botaoQueInsere(texto, classe, aoInserir) {
  const botao = document.createElement('button');
  botao.type = 'button';
  botao.className = classe;
  botao.textContent = texto;
  botao.title = `Colocar "${texto}" no terminal`;
  botao.addEventListener('click', () => aoInserir(texto));
  return botao;
}

const FRASES_DAS_ESTRELAS = {
  3: 'Investigação perfeita!',
  2: 'Muito bem, detetive!',
  1: 'Caso resolvido! Tente de novo para ganhar mais estrelas.',
};

/** O motivo de cada estrela, com o que a pessoa fez: a primeira vem de resolver o caso. */
function motivosDasEstrelas({ dicasDaResposta = 0, erros = 0 }) {
  return [
    { ganhou: true, texto: 'Resolveu o caso' },
    {
      ganhou: dicasDaResposta === 0,
      texto: dicasDaResposta === 0
        ? 'Não abriu a dica que mostra a resposta'
        : `Abriu a dica da resposta em ${dicasDaResposta} ${dicasDaResposta === 1 ? 'fase' : 'fases'}`,
    },
    {
      ganhou: erros === 0,
      texto: erros === 0 ? 'Não errou nenhuma resposta' : `Errou ${erros} ${erros === 1 ? 'resposta' : 'respostas'}`,
    },
  ];
}

/** As estrelas da tentativa (de 1 a 3), a frase e o motivo de cada estrela. */
function mostrarEstrelas(investigacao) {
  const estrelas = investigacao.estrelas ?? 1;
  const fila = $('#estrelas-fila');
  fila.setAttribute('aria-label', `${estrelas} de 3 estrelas`);
  [...fila.children].forEach((estrela, indice) => {
    estrela.classList.toggle('estrela--ganha', indice < estrelas);
    estrela.style.setProperty('--ordem', indice);
  });
  $('#estrelas-frase').textContent = FRASES_DAS_ESTRELAS[estrelas] ?? '';
  $('#estrelas-motivos').replaceChildren(...motivosDasEstrelas(investigacao).map(({ ganhou, texto }) => {
    const item = document.createElement('li');
    item.className = `motivo motivo--${ganhou ? 'ganhou' : 'faltou'}`;
    const leitura = document.createElement('span');
    leitura.className = 'visualmente-oculto';
    leitura.textContent = ganhou ? 'Estrela ganha: ' : 'Estrela que faltou: ';
    item.append(icone(ganhou ? 'icone-check' : 'icone-x'), leitura, texto);
    return item;
  }));
  const tentativa = $('#estrelas-tentativa');
  tentativa.hidden = (investigacao.tentativa ?? 1) <= 1;
  tentativa.textContent = `${investigacao.tentativa}ª tentativa`;
}

/** Preenche a tela de caso encerrado: o caso, as estrelas, o placar da tentativa e o epílogo. */
export function mostrarEncerramento({ investigacao, epilogo, caso, trilha = [] }) {
  $('#encerramento-caso').textContent = caso ? `Caso ${caso.numero} · ${caso.titulo}` : '';
  // O emblema do caso resolvido: o Pato de Ouro no caso 1, e o desenho de cada caso nos outros
  const emblema = caso && document.getElementById(`icone-caso-${caso.numero}`) ? `icone-caso-${caso.numero}` : 'icone-pato';
  $('#emblema-caso use').setAttribute('href', `#${emblema}`);
  mostrarEstrelas(investigacao);
  $('#placar-agente').textContent = investigacao.agente;
  $('#placar-tempo').textContent = formatarDuracao(investigacao.segundos * 1000);
  $('#placar-consultas').textContent = investigacao.consultas;
  $('#placar-dicas').textContent = investigacao.dicas ?? 0;
  $('#placar-erros').textContent = investigacao.erros ?? 0;
  const noRanking = investigacao.segundosNoRanking ?? investigacao.segundos;
  const somado = noRanking - investigacao.segundos;
  $('#placar-ranking').textContent = somado > 0
    ? `Tempo no ranking: ${formatarDuracao(noRanking * 1000)} (${formatarDuracao(investigacao.segundos * 1000)} `
      + `de investigação + ${duracaoFalada(somado)} de dicas e erros).`
    : `Tempo no ranking: ${formatarDuracao(noRanking * 1000)}, sem nada somado por dicas ou erros.`;
  $('#epilogo').replaceChildren(...paragrafos(epilogo ?? ''));
  desenharTrilha(trilha.length + 1, trilha);
}

/** 45 vira "45 s"; 125 vira "2 min 5 s"; 3720 vira "1 h 2 min". */
export function duracaoFalada(segundos) {
  const horas = Math.floor(segundos / 3600);
  const minutos = Math.floor((segundos % 3600) / 60);
  const resto = segundos % 60;
  const partes = [];
  if (horas) partes.push(`${horas} h`);
  if (minutos) partes.push(`${minutos} min`);
  if (resto && !horas) partes.push(`${resto} s`);
  return partes.join(' ') || '0 s';
}

/** 3725000 ms viram "01:02:05". */
export function formatarDuracao(milissegundos) {
  const total = Math.max(0, Math.floor(milissegundos / 1000));
  const partes = [Math.floor(total / 3600), Math.floor((total % 3600) / 60), total % 60];
  return partes.map((parte) => String(parte).padStart(2, '0')).join(':');
}
