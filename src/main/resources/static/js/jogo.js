// Controla as telas do jogo: abertura, investigação e encerramento.
import { api, sessao } from './api.js';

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

async function abrirInvestigacao() {
  $('#hud-agente').textContent = sessao.ler()?.nome ?? '-';
  mostrarTela('investigacao');
}

// ---------------------------------------------------------------- início

$('#form-cadastro').addEventListener('submit', cadastrar);
$('#botao-continuar').addEventListener('click', abrirInvestigacao);
$('#botao-recomecar').addEventListener('click', recomecar);
$('#botao-pausar').addEventListener('click', () => prepararAbertura());
prepararAbertura();
