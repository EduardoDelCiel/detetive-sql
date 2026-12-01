// Controla as telas do jogo: abertura, investigação e encerramento.
import { api, sessao } from './api.js';
import { criarTerminal } from './terminal.js';
import { mostrarCarregando, mostrarErro, mostrarResultado } from './resultado.js';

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
let consultasFeitas = 0;

async function abrirInvestigacao() {
  $('#hud-agente').textContent = sessao.ler()?.nome ?? '-';
  if (terminal.vazio()) terminal.escrever(CONSULTA_INICIAL);
  mostrarTela('investigacao');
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
  sessao.esquecer();
  prepararAbertura('Não encontrei sua investigação. Comece uma nova.');
}

// ---------------------------------------------------------------- início

$('#form-cadastro').addEventListener('submit', cadastrar);
$('#botao-continuar').addEventListener('click', abrirInvestigacao);
$('#botao-recomecar').addEventListener('click', recomecar);
$('#botao-pausar').addEventListener('click', () => prepararAbertura());
prepararAbertura();
