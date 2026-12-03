// Controla as telas do jogo: abertura, mapa dos casos, investigação e encerramento.
import { api, sessao } from './api.js';
import { criarTerminal, realcar } from './terminal.js';
import { limparResultado, mostrarCarregando, mostrarErro, mostrarResultado } from './resultado.js';
import { formatarDuracao, mostrarEncerramento, mostrarFase } from './dossie.js';
import { datilografar, semMovimento } from './efeitos.js';
import { iniciarTema } from './tema.js';
import { criarDicas } from './dicas.js';
import { abrirJanelaDoRanking, carregarRanking } from './ranking.js';
import { criarMapa } from './mapa.js';

const $ = (seletor) => document.querySelector(seletor);

const telas = {
  abertura: $('#abertura'),
  mapa: $('#mapa'),
  investigacao: $('#investigacao'),
  encerramento: $('#encerramento'),
};
const TITULO = document.title;

function mostrarTela(nome) {
  for (const [chave, tela] of Object.entries(telas)) tela.hidden = chave !== nome;
  if (nome !== 'mapa') mapa.parar(); // a animação do mapa para quando a pessoa sai dele
  window.scrollTo(0, 0);
}

function mostrarMensagem(elemento, texto) {
  elemento.textContent = texto;
  elemento.hidden = !texto;
}

const telaPequena = () => window.matchMedia('(max-width: 640px)').matches;

// ------------------------------------------------------------- abertura

/** Mostra a abertura: criar conta ou entrar, ou a opção de abrir o mapa com a conta deste aparelho. */
function prepararAbertura(aviso = '') {
  const salva = sessao.ler();
  $('#acesso-contas').hidden = Boolean(salva);
  $('#retomar').hidden = !salva;
  if (salva) $('#retomar-nome').textContent = salva.nome;
  mostrarMensagem($('#erro-cadastro'), salva ? '' : aviso);
  mostrarMensagem($('#erro-retomar'), salva ? aviso : '');
  document.title = TITULO;
  mostrarTela('abertura');
}

// As abas Criar conta e Já tenho conta: as setas trocam de aba, como em qualquer lista de abas
const abas = [$('#aba-criar'), $('#aba-entrar')];

function escolherAba(aba) {
  for (const outra of abas) {
    const escolhida = outra === aba;
    outra.setAttribute('aria-selected', String(escolhida));
    outra.tabIndex = escolhida ? 0 : -1;
    $(`#${outra.getAttribute('aria-controls')}`).hidden = !escolhida;
  }
}

/** Lê o nome e a senha de um formulário, avisando o que falta. Devolve null se faltar algo. */
function lerConta(campoNome, campoSenha, erro, { senhaMinima = 1 } = {}) {
  const nome = campoNome.value.trim();
  const senha = campoSenha.value;
  if (!nome) {
    mostrarMensagem(erro, 'Digite seu nome de detetive.');
    campoNome.focus();
    return null;
  }
  if (senha.length < senhaMinima) {
    mostrarMensagem(erro, senhaMinima > 1 ? `A senha precisa ter pelo menos ${senhaMinima} caracteres.` : 'Digite a senha.');
    campoSenha.focus();
    return null;
  }
  return { nome, senha };
}

/** Cria a conta e abre o mapa, já com a ficha do primeiro caso: com a conta, dá para entrar de qualquer aparelho. */
async function cadastrar(evento) {
  evento.preventDefault();
  const erro = $('#erro-cadastro');
  const conta = lerConta($('#nome'), $('#senha'), erro, { senhaMinima: 6 });
  if (!conta) return;
  const botao = evento.submitter ?? evento.target.querySelector('button');
  botao.disabled = true;
  mostrarMensagem(erro, '');
  try {
    const { token } = await api.cadastrar(conta.nome, conta.senha);
    sessao.salvar({ token, nome: conta.nome });
    $('#senha').value = '';
    await abrirMapa({ vindoDe: 'cadastro' });
  } catch (falha) {
    mostrarMensagem(erro, falha.message);
  } finally {
    botao.disabled = false;
  }
}

/** Entra na conta, de qualquer aparelho, e abre o mapa: dali a pessoa continua de onde parou. */
async function entrarNaConta(evento) {
  evento.preventDefault();
  const erro = $('#erro-entrar');
  const conta = lerConta($('#nome-entrar'), $('#senha-entrar'), erro);
  if (!conta) return;
  const botao = evento.submitter ?? evento.target.querySelector('button');
  botao.disabled = true;
  mostrarMensagem(erro, '');
  try {
    const { token, nome } = await api.entrar(conta.nome, conta.senha);
    sessao.salvar({ token, nome });
    $('#senha-entrar').value = '';
    await abrirMapa();
  } catch (falha) {
    mostrarMensagem(erro, falha.message);
    $('#senha-entrar').select();
  } finally {
    botao.disabled = false;
  }
}

/** Sai da conta só neste aparelho: o token deixa de valer no servidor e some do navegador. */
async function sairDaConta() {
  await api.sair().catch(() => {});
  sessao.esquecer();
  prepararAbertura();
  $('#nome-entrar').focus();
}

// ------------------------------------------------------------------ mapa

const mapa = criarMapa({
  aoInvestigar: (caso) => entrarNoCaso(() => api.abrirCaso(caso)),
  aoVerResultado: (caso) => entrarNoCaso(() => api.abrirCaso(caso)),
  aoTreinar: (caso, ordem) => entrarNoCaso(() => api.treinar(caso, ordem)),
  aoTentarDeNovo: (caso) => perguntarSeTentaDeNovo(caso),
  aoVerRanking: (caso) => abrirJanelaDoRanking({ caso }),
});

/**
 * Abre o mapa dos casos. vindoDe diz de onde a pessoa chegou ('cadastro',
 * 'fase', 'caso' ou 'treino'): o caminho que abriu desde a última vez se desenha.
 */
async function abrirMapa({ vindoDe } = {}) {
  pararRelogio();
  dicas.fechar();
  mostrarMensagem($('#mapa-erro'), '');
  try {
    const dados = await api.mapa();
    mostrarTela('mapa');
    document.title = 'Detetive SQL · Mapa dos casos';
    await mapa.mostrar(dados, { vindoDe });
  } catch (falha) {
    if (falha.status === 401) perderSessao();
    else if (!telas.mapa.hidden) mostrarMensagem($('#mapa-erro'), falha.message);
    else prepararAbertura(falha.message);
  }
}

let entrando = false;

/** Entra num caso pelo mapa (abrir, continuar, ver o resultado ou treinar) e mostra a fase. */
async function entrarNoCaso(acao) {
  if (entrando) return;
  entrando = true;
  mostrarMensagem($('#mapa-erro'), '');
  try {
    await acao();
    await carregarFase();
  } catch (falha) {
    if (falha.status === 401) perderSessao();
    else mostrarMensagem($('#mapa-erro'), falha.message);
  } finally {
    entrando = false;
  }
}

// ---------------------------------------------------------- investigação

const terminal = criarTerminal({ aoExecutar: executarConsulta });
const dicas = criarDicas({
  aoUsarConsulta: (sql) => {
    terminal.escrever(sql);
    trazerParaPerto($('.terminal'));
  },
  aoPerderSessao: () => perderSessao(),
  aoRecarregar: () => carregarFase(),
});
let consultasFeitas = 0;
let relogio = null;
let conceitoAtual = '';          // o conceito de SQL da fase, para a colinha destacar
let casoAtual = null;            // o caso em investigação: número, título e lugar
let faseNaTela = null;           // a fase mostrada (de 1 a 4): a resposta diz de qual fase é
let treinoAtual = false;         // se a tentativa é um treino de fase (não vale no ranking)
let casoDoTerminal = null;       // o caso das consultas que estão no terminal
let investigacaoEncerrada = null; // o placar da tentativa que terminou, para compartilhar
let resultadoDoRanking = null;    // a colocação no ranking, quando chegar

/** A consulta que aparece no terminal quando um caso começa: espiar a primeira tabela da fase. */
const consultaInicial = (tabelas) =>
  `-- Escreva sua consulta e aperte Executar\nSELECT *\nFROM ${tabelas[0]?.nome ?? 'nome_da_tabela'}\nLIMIT 10;`;

/** A mesa limpa para um caso novo: a consulta inicial no terminal, sem resultado e sem resposta. */
function limparMesa(tabelas) {
  terminal.escrever(consultaInicial(tabelas));
  limparResultado();
  $('#resposta').value = '';
  $('#retorno-resposta').textContent = '';
}

/** Busca a fase atual e mostra o dossiê, ou a tela de caso encerrado. O treino que acabou volta para o mapa. */
async function carregarFase() {
  const dados = await api.faseAtual();
  const { investigacao } = dados;
  casoAtual = dados.caso ?? null;
  faseNaTela = dados.numero ?? null;
  treinoAtual = Boolean(investigacao.treino);
  if (dados.terminou && treinoAtual) {
    await abrirMapa({ vindoDe: 'treino' });
    return;
  }
  $('#hud-agente').textContent = investigacao.agente;
  $('#hud-caso').textContent = casoAtual ? `Caso ${casoAtual.numero} · ${casoAtual.titulo}` : '';
  if (casoAtual) document.title = `Detetive SQL · ${casoAtual.titulo}`;
  // no treino e da segunda tentativa em diante, o HUD lembra que o relógio começou de novo
  const rotuloDoTempo = $('#hud-tempo-rotulo');
  if (treinoAtual) {
    rotuloDoTempo.textContent = 'Treino';
    rotuloDoTempo.title = 'Tempo do treino: jogar de novo uma fase resolvida não conta no ranking';
  } else {
    rotuloDoTempo.textContent = investigacao.tentativa > 1 ? `${investigacao.tentativa}ª tentativa` : 'Tempo';
    rotuloDoTempo.title = investigacao.tentativa > 1
      ? `Tempo da ${investigacao.tentativa}ª tentativa: o relógio começou do zero`
      : 'Tempo de investigação';
  }
  consultasFeitas = investigacao.consultas;
  $('#hud-consultas').textContent = consultasFeitas;
  if (dados.terminou) {
    pararRelogio();
    dicas.fechar();
    mostrarEncerramento(dados);
    mostrarMensagem($('#erro-encerramento'), '');
    $('#retorno-compartilhar').textContent = '';
    investigacaoEncerrada = investigacao;
    resultadoDoRanking = null;
    mostrarTela('encerramento');
    carregarRanking($('#ranking-final'), { tentativaAtual: investigacao.tentativa, caso: casoAtual?.numero ?? 1 })
      .then((ranking) => { resultadoDoRanking = ranking; });
    return;
  }
  // num caso novo, o terminal começa com a consulta que espia a primeira tabela dele
  if ((casoAtual?.numero ?? null) !== casoDoTerminal) {
    limparMesa(dados.tabelas);
    casoDoTerminal = casoAtual?.numero ?? null;
  }
  $('#selo-treino').hidden = !treinoAtual;
  conceitoAtual = dados.conceito ?? '';
  ligarRelogio(investigacao.segundos);
  mostrarFase(dados, (nome) => terminal.inserir(nome));
  terminal.definirTabelas(dados.tabelas);
  dicas.mostrar(dados);
  mostrarTela('investigacao');
  mostrarComoJogarNaPrimeiraVez();
}

// ---------------------------------------------------------- como jogar

const comoJogar = $('#como-jogar');
const CHAVE_COMO_JOGAR = 'detetive-sql:como-jogar';
let comoJogarJaApareceu = false;

function abrirComoJogar() {
  if (!comoJogar.open) comoJogar.showModal();
}

/** Na primeira investigação deste navegador, explica os 4 passos. */
function mostrarComoJogarNaPrimeiraVez() {
  if (comoJogarJaApareceu) return;
  comoJogarJaApareceu = true;
  try {
    if (localStorage.getItem(CHAVE_COMO_JOGAR)) return;
    localStorage.setItem(CHAVE_COMO_JOGAR, 'visto');
  } catch {
    // sem armazenamento local, aparece uma vez a cada vez que a página abre
  }
  abrirComoJogar();
}

/**
 * O tempo conta desde o cadastro: o servidor diz quantos segundos já passaram
 * e o HUD continua a contagem daí. Recarregar a página não zera.
 */
function ligarRelogio(segundos) {
  pararRelogio();
  const inicio = Date.now() - segundos * 1000;
  const atualizar = () => {
    $('#hud-tempo').textContent = formatarDuracao(Date.now() - inicio);
  };
  atualizar();
  relogio = setInterval(atualizar, 1000);
}

function pararRelogio() {
  clearInterval(relogio);
}

// ------------------------------------------------------------- conclusão

async function enviarResposta(evento) {
  evento.preventDefault();
  const campo = $('#resposta');
  const retorno = $('#retorno-resposta');
  const resposta = campo.value.trim();
  if (!resposta) {
    retorno.textContent = 'Escreva a resposta antes de enviar.';
    campo.focus();
    return;
  }
  const botao = evento.submitter ?? evento.target.querySelector('button');
  botao.disabled = true;
  try {
    const { acertou, terminou } = await api.responder(resposta, casoAtual?.numero, faseNaTela);
    if (!acertou) {
      retorno.textContent = 'Resposta incorreta. Continue investigando.';
      await mostrarAviso('erro', 'Acesso negado', 'Essa não é a resposta. Os dados ainda escondem alguma coisa.');
      campo.select();
      return;
    }
    campo.value = '';
    retorno.textContent = '';
    if (treinoAtual) {
      // o treino termina na fase treinada: de volta ao mapa
      await mostrarAviso('acerto', 'Treino concluído', 'Você resolveu a fase de novo. Voltando ao mapa…');
      await abrirMapa({ vindoDe: 'treino' });
    } else if (terminou) {
      await mostrarAviso('fim', 'Caso resolvido', 'Você encontrou o culpado.', 2400);
      await carregarFase();
    } else {
      // no mapa, o caminho até a próxima fase se desenha e o detetive anda até lá
      await mostrarAviso('acerto', 'Pista confirmada', 'Abrindo o caminho até a próxima fase…');
      await abrirMapa({ vindoDe: 'fase' });
    }
  } catch (falha) {
    if (falha.status === 401) perderSessao();
    else if (falha.status === 409) {
      // a fase mudou (resolvida em outra aba, por exemplo): a resposta não foi conferida, e a tela vai para a fase atual
      campo.value = '';
      await carregarFase();
    } else retorno.textContent = falha.message;
  } finally {
    botao.disabled = false;
  }
}

/** Mostra o aviso por cima da tela e espera ele sumir. A barra do aviso enche nesse tempo. */
function mostrarAviso(tipo, titulo, texto, duracao = 1800) {
  const aviso = $('#aviso');
  aviso.className = `aviso aviso--${tipo}`;
  aviso.style.setProperty('--duracao', `${duracao}ms`);
  $('#aviso-titulo').textContent = titulo;
  $('#aviso-texto').textContent = texto;
  aviso.hidden = false;
  return new Promise((pronto) => {
    setTimeout(() => {
      aviso.hidden = true;
      pronto();
    }, duracao);
  });
}

// ---------------------------------------------------------------- colinha

const colinha = $('#colinha');
// os exemplos da colinha ganham as mesmas cores do terminal
for (const bloco of colinha.querySelectorAll('pre')) {
  bloco.innerHTML = realcar(bloco.textContent).trimEnd();
}

/**
 * Abre a colinha com o conceito da fase atual em destaque. Quando mais de uma
 * parte combina, a colinha rola até a que aparece primeiro no nome do conceito:
 * em "LEFT JOIN", a do LEFT JOIN, e não a do JOIN.
 */
function abrirColinha() {
  const conceito = conceitoAtual.toLowerCase();
  let principal = null;
  let posicaoDoPrincipal = Infinity;
  for (const item of colinha.querySelectorAll('.colinha__item')) {
    const posicoes = conceito
      ? item.dataset.conceitos.split(' ').map((chave) => conceito.indexOf(chave)).filter((posicao) => posicao >= 0)
      : [];
    item.classList.toggle('colinha__item--fase', posicoes.length > 0);
    const posicao = Math.min(...posicoes);
    if (posicao < posicaoDoPrincipal) {
      principal = item;
      posicaoDoPrincipal = posicao;
    }
  }
  if (!colinha.open) colinha.showModal();
  if (principal) principal.scrollIntoView({ block: 'nearest' });
  else colinha.scrollTop = 0;
}

// ----------------------------------------------------------- compartilhar

/** O texto para compartilhar: as estrelas, o tempo e a colocação no ranking (a da melhor tentativa). */
function textoDoResultado() {
  const caso = casoAtual?.titulo ?? 'o caso';
  const melhor = resultadoDoRanking?.voce;
  const estrelas = melhor?.estrelas ?? investigacaoEncerrada?.estrelas ?? 1;
  const segundos = melhor?.segundos ?? investigacaoEncerrada?.segundosNoRanking ?? investigacaoEncerrada?.segundos ?? 0;
  let texto = `Resolvi o caso "${caso}" no Detetive SQL, um jogo de investigação com SQL de verdade: `
    + `${'★'.repeat(estrelas)}${'☆'.repeat(3 - estrelas)} em ${formatarDuracao(segundos * 1000)}`;
  if (melhor) {
    const total = resultadoDoRanking.total;
    texto += `, ${melhor.posicao}º lugar entre ${total} ${total === 1 ? 'detetive' : 'detetives'}`;
  }
  return `${texto}. Consegue me passar?`;
}

/**
 * No celular, abre a janela de compartilhar do aparelho. No computador, copia o
 * texto com o endereço do jogo, para colar no LinkedIn ou onde a pessoa quiser.
 */
async function compartilhar() {
  const texto = textoDoResultado();
  const endereco = `${location.origin}${location.pathname}`;
  const retorno = $('#retorno-compartilhar');
  retorno.textContent = '';
  try {
    if (navigator.share && window.matchMedia('(pointer: coarse)').matches) {
      await navigator.share({ title: 'Detetive SQL', text: texto, url: endereco });
      return;
    }
    await navigator.clipboard.writeText(`${texto} ${endereco}`);
    retorno.textContent = 'Resultado copiado! É só colar no LinkedIn, no WhatsApp ou onde quiser.';
  } catch (falha) {
    if (falha?.name === 'AbortError') return; // a pessoa fechou a janela de compartilhar
    retorno.textContent = `Copie e compartilhe: ${texto} ${endereco}`;
  }
}

// -------------------------------------------------------- tentar de novo

const dialogoTentar = $('#dialogo-tentar');
let casoParaTentar = null; // o caso escolhido no mapa; sem ele, é o caso que acabou de terminar

/** Pergunta antes: a nova tentativa começa da fase 1, com o relógio zerado. */
function perguntarSeTentaDeNovo(caso = null) {
  casoParaTentar = caso;
  dialogoTentar.returnValue = '';
  dialogoTentar.showModal();
}

/**
 * Começa a nova tentativa no servidor e abre a fase 1 com tudo limpo: o
 * terminal, o resultado e a resposta. O ranking continua com a melhor tentativa.
 * Pelo mapa, o caso escolhido é aberto antes.
 */
async function tentarDeNovo() {
  const peloMapa = casoParaTentar !== null;
  const botao = $('#botao-tentar-de-novo');
  const erro = peloMapa ? $('#mapa-erro') : $('#erro-encerramento');
  botao.disabled = true;
  mostrarMensagem(erro, '');
  try {
    if (peloMapa) await api.abrirCaso(casoParaTentar);
    await api.tentarDeNovo();
  } catch (falha) {
    if (falha.status === 401) {
      perderSessao();
      return;
    }
    // 409: a nova tentativa já tinha começado (em outra aba, por exemplo); é só abrir a fase
    if (falha.status !== 409) {
      mostrarMensagem(erro, falha.message);
      return;
    }
  } finally {
    botao.disabled = false;
  }
  casoDoTerminal = null; // a nova tentativa começa com a mesa limpa
  try {
    await carregarFase();
  } catch (falha) {
    if (falha.status === 401) perderSessao();
    else mostrarMensagem(erro, falha.message);
  }
}

async function executarConsulta(sql) {
  mostrarCarregando();
  const inicio = performance.now();
  try {
    const resultado = await api.consultar(sql);
    mostrarResultado(resultado, Math.round(performance.now() - inicio), anotarNaConclusao, sql);
    contarConsulta();
  } catch (falha) {
    if (falha.status === 401) {
      perderSessao();
      return;
    }
    mostrarErro(falha.message);
    if (falha.status === 400) contarConsulta();
  }
  trazerParaPerto($('.resultado'));
}

/** No celular os painéis ficam um embaixo do outro: rola a tela até o painel, se ele estiver fora de vista. */
function trazerParaPerto(painel) {
  const { top } = painel.getBoundingClientRect();
  if (top < 0 || top > window.innerHeight * 0.6) {
    painel.scrollIntoView({ behavior: semMovimento() ? 'auto' : 'smooth', block: 'start' });
  }
}

/** Acrescenta o valor da célula tocada à resposta, separado por vírgula, sem repetir. */
function anotarNaConclusao(valor) {
  const campo = $('#resposta');
  const valores = campo.value.split(',').map((item) => item.trim()).filter(Boolean);
  if (!valores.includes(valor)) valores.push(valor);
  campo.value = valores.join(', ');
  $('#retorno-resposta').textContent = `Anotado na conclusão: ${valor}`;
}

function contarConsulta() {
  consultasFeitas += 1;
  $('#hud-consultas').textContent = consultasFeitas;
}

/** O servidor não reconhece mais o token (o banco foi recriado, por exemplo). */
function perderSessao() {
  pararRelogio();
  dicas.fechar();
  sessao.esquecer();
  prepararAbertura('Não encontrei sua investigação. Comece uma nova.');
}

/** O sinal do HUD: verde enquanto o servidor responde, vermelho quando a conexão cai. */
function mostrarConexao(online) {
  const sinal = $('#hud-sinal');
  sinal.dataset.estado = online ? 'online' : 'offline';
  sinal.textContent = online ? 'Linha segura' : 'Sem sinal';
}

// ---------------------------------------------------------------- início

$('#form-cadastro').addEventListener('submit', cadastrar);
$('#form-entrar').addEventListener('submit', entrarNaConta);
for (const aba of abas) {
  aba.addEventListener('click', () => escolherAba(aba));
  aba.addEventListener('keydown', (evento) => {
    if (evento.key !== 'ArrowRight' && evento.key !== 'ArrowLeft') return;
    const outra = abas[(abas.indexOf(aba) + 1) % abas.length];
    escolherAba(outra);
    outra.focus();
  });
}
$('#botao-continuar').addEventListener('click', () => abrirMapa());
$('#botao-recomecar').addEventListener('click', sairDaConta);
$('#botao-sair-mapa').addEventListener('click', () => prepararAbertura());
$('#botao-mapa').addEventListener('click', () => abrirMapa());
$('#form-resposta').addEventListener('submit', enviarResposta);
$('#botao-tentar-de-novo').addEventListener('click', () => perguntarSeTentaDeNovo());
dialogoTentar.addEventListener('close', () => {
  if (dialogoTentar.returnValue === 'comecar') tentarDeNovo();
});
$('#botao-ir-mapa').addEventListener('click', () => abrirMapa({ vindoDe: 'caso' }));
$('#botao-compartilhar').addEventListener('click', compartilhar);
$('#botao-colinha').addEventListener('click', abrirColinha);
window.addEventListener('detetive:conexao', (evento) => mostrarConexao(evento.detail.online));
$('#botao-como-jogar').addEventListener('click', abrirComoJogar);
// O ranking público, pela abertura e pelo mapa: busca de novo a cada vez que abre
$('#botao-ranking').addEventListener('click', () => abrirJanelaDoRanking());
$('#botao-ranking-mapa').addEventListener('click', () => abrirJanelaDoRanking());
iniciarTema();

// A coluna da pista fica parada logo abaixo do HUD, que muda de altura conforme a largura da tela
new ResizeObserver(([hud]) => {
  document.documentElement.style.setProperty('--altura-hud', `${Math.round(hud.target.getBoundingClientRect().height)}px`);
}).observe($('.hud'));

// No celular os arquivos começam fechados, para o terminal ficar perto da pista
if (telaPequena()) $('.arquivos').open = false;
prepararAbertura();
datilografar($('#historia'), $('#botao-pular'));
