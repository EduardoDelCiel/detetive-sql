// Controla as telas do jogo: abertura, investigação e encerramento.
import { api, sessao } from './api.js';
import { criarTerminal } from './terminal.js';
import { mostrarCarregando, mostrarErro, mostrarResultado } from './resultado.js';
import { formatarDuracao, mostrarEncerramento, mostrarFase } from './dossie.js';
import { datilografar, semMovimento } from './efeitos.js';
import { iniciarTema } from './tema.js';
import { criarDicas } from './dicas.js';
import { carregarRanking } from './ranking.js';

const $ = (seletor) => document.querySelector(seletor);

const telas = {
  abertura: $('#abertura'),
  investigacao: $('#investigacao'),
  encerramento: $('#encerramento'),
};

function mostrarTela(nome) {
  for (const [chave, tela] of Object.entries(telas)) tela.hidden = chave !== nome;
  window.scrollTo(0, 0);
}

function mostrarMensagem(elemento, texto) {
  elemento.textContent = texto;
  elemento.hidden = !texto;
}

const telaPequena = () => window.matchMedia('(max-width: 640px)').matches;

// ------------------------------------------------------------- abertura

/** Mostra a abertura: o cadastro, ou a opção de continuar a investigação salva. */
function prepararAbertura(aviso = '') {
  const salva = sessao.ler();
  $('#form-cadastro').hidden = Boolean(salva);
  $('#retomar').hidden = !salva;
  if (salva) $('#retomar-nome').textContent = salva.nome;
  mostrarMensagem($('#erro-cadastro'), salva ? '' : aviso);
  mostrarMensagem($('#erro-retomar'), salva ? aviso : '');
  mostrarTela('abertura');
}

async function cadastrar(evento) {
  evento.preventDefault();
  const nome = $('#nome').value.trim();
  const erro = $('#erro-cadastro');
  if (!nome) {
    mostrarMensagem(erro, 'Digite seu nome de detetive.');
    $('#nome').focus();
    return;
  }
  const botao = evento.submitter ?? evento.target.querySelector('button');
  botao.disabled = true;
  mostrarMensagem(erro, '');
  try {
    const { token } = await api.cadastrar(nome);
    sessao.salvar({ token, nome });
    await abrirInvestigacao();
  } catch (falha) {
    mostrarMensagem(erro, falha.message);
  } finally {
    botao.disabled = false;
  }
}

function recomecar() {
  sessao.esquecer();
  prepararAbertura();
  $('#nome').focus();
}

// ---------------------------------------------------------- investigação

const CONSULTA_INICIAL = '-- Escreva sua consulta e aperte Executar\nSELECT *\nFROM acessos\nLIMIT 10;';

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

async function abrirInvestigacao() {
  if (terminal.vazio()) terminal.escrever(CONSULTA_INICIAL);
  try {
    await carregarFase();
  } catch (falha) {
    if (falha.status === 401) perderSessao();
    else prepararAbertura(falha.message);
  }
}

/** Busca a fase atual e mostra o dossiê, ou a tela de caso encerrado. */
async function carregarFase() {
  const dados = await api.faseAtual();
  $('#hud-agente').textContent = dados.investigacao.agente;
  consultasFeitas = dados.investigacao.consultas;
  $('#hud-consultas').textContent = consultasFeitas;
  if (dados.terminou) {
    pararRelogio();
    dicas.fechar();
    mostrarEncerramento(dados);
    mostrarTela('encerramento');
    carregarRanking($('#ranking-final'));
    return;
  }
  ligarRelogio(dados.investigacao.segundos);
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
    const { acertou, terminou } = await api.responder(resposta);
    if (!acertou) {
      retorno.textContent = 'Resposta incorreta. Continue investigando.';
      await mostrarAviso('erro', 'Acesso negado', 'Essa não é a resposta. Os dados ainda escondem alguma coisa.');
      campo.select();
      return;
    }
    campo.value = '';
    retorno.textContent = '';
    if (terminou) await mostrarAviso('fim', 'Caso resolvido', 'Você encontrou o culpado.', 2400);
    else await mostrarAviso('acerto', 'Pista confirmada', 'Abrindo o próximo dossiê…');
    await carregarFase();
  } catch (falha) {
    if (falha.status === 401) perderSessao();
    else if (falha.status === 409) await carregarFase();
    else retorno.textContent = falha.message;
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

function novaInvestigacao() {
  sessao.esquecer();
  $('#nome').value = '';
  prepararAbertura();
}

async function executarConsulta(sql) {
  mostrarCarregando();
  const inicio = performance.now();
  try {
    const resultado = await api.consultar(sql);
    mostrarResultado(resultado, Math.round(performance.now() - inicio), anotarNaConclusao);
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
$('#botao-continuar').addEventListener('click', abrirInvestigacao);
$('#botao-recomecar').addEventListener('click', recomecar);
$('#botao-sair').addEventListener('click', () => {
  pararRelogio();
  dicas.fechar();
  prepararAbertura();
});
$('#form-resposta').addEventListener('submit', enviarResposta);
$('#botao-nova-investigacao').addEventListener('click', novaInvestigacao);
window.addEventListener('detetive:conexao', (evento) => mostrarConexao(evento.detail.online));
$('#botao-como-jogar').addEventListener('click', abrirComoJogar);
// O ranking público, pelo botão da abertura: busca de novo a cada vez que abre
$('#botao-ranking').addEventListener('click', () => {
  $('#dialogo-ranking').showModal();
  carregarRanking($('#ranking-publico'));
});
iniciarTema();

// A coluna da pista fica parada logo abaixo do HUD, que muda de altura conforme a largura da tela
new ResizeObserver(([hud]) => {
  document.documentElement.style.setProperty('--altura-hud', `${Math.round(hud.target.getBoundingClientRect().height)}px`);
}).observe($('.hud'));

// No celular os arquivos começam fechados, para o terminal ficar perto da pista
if (telaPequena()) $('.arquivos').open = false;
prepararAbertura();
datilografar($('#historia'), $('#botao-pular'));
