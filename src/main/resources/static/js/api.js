// Conversa com a API do jogo. O token do jogador vai no cabeçalho Authorization.

const CHAVE = 'detetive-sql:sessao';
let sessaoEmMemoria = null;

/** O token e o nome do jogador, guardados no navegador para ele continuar depois. */
export const sessao = {
  ler() {
    try {
      const salva = localStorage.getItem(CHAVE);
      if (salva) return JSON.parse(salva);
    } catch {
      // navegador sem armazenamento local: a sessão fica só nesta aba
    }
    return sessaoEmMemoria;
  },
  salvar(dados) {
    sessaoEmMemoria = dados;
    try {
      localStorage.setItem(CHAVE, JSON.stringify(dados));
    } catch {
      // fica só na memória
    }
  },
  esquecer() {
    sessaoEmMemoria = null;
    try {
      localStorage.removeItem(CHAVE);
    } catch {
      // nada a apagar
    }
  },
};

/** Erro devolvido pela API, já com a mensagem para mostrar ao jogador. */
export class ErroDaApi extends Error {
  constructor(mensagem, status) {
    super(mensagem);
    this.status = status;
  }
}

/** Avisa a tela quando a conexão com o servidor cai ou volta: o HUD mostra isso. */
function avisarConexao(online) {
  window.dispatchEvent(new CustomEvent('detetive:conexao', { detail: { online } }));
}

async function pedir(metodo, caminho, corpo) {
  const cabecalhos = { Accept: 'application/json' };
  if (corpo !== undefined) cabecalhos['Content-Type'] = 'application/json';
  const token = sessao.ler()?.token;
  if (token) cabecalhos.Authorization = `Bearer ${token}`;

  let resposta;
  try {
    resposta = await fetch(caminho, {
      method: metodo,
      headers: cabecalhos,
      body: corpo === undefined ? undefined : JSON.stringify(corpo),
    });
  } catch {
    avisarConexao(false);
    throw new ErroDaApi('Sem conexão com o servidor. Confira se a aplicação está rodando.', 0);
  }
  avisarConexao(true);
  const dados = await resposta.json().catch(() => ({}));
  if (!resposta.ok) {
    throw new ErroDaApi(dados.erro ?? `O servidor respondeu com o erro ${resposta.status}.`, resposta.status);
  }
  return dados;
}

export const api = {
  cadastrar: (nome, senha) => pedir('POST', '/jogadores', { nome, senha }),
  entrar: (nome, senha) => pedir('POST', '/sessoes', { nome, senha }),
  sair: () => pedir('DELETE', '/sessoes'),
  faseAtual: () => pedir('GET', '/fases/atual'),
  consultar: (sql) => pedir('POST', '/consultas', { sql }),
  // caso e fase dizem de qual fase é o pedido: se a fase já mudou (em outra aba, por
  // exemplo), o servidor responde 409 sem conferir nada, e a tela carrega a fase atual
  responder: (resposta, caso, fase) => pedir('POST', '/respostas', { resposta, caso, fase }),
  abrirDica: (numero, caso, fase) => pedir('POST', '/dicas', { numero, caso, fase }),
  tentarDeNovo: () => pedir('POST', '/tentativas'),
  casos: () => pedir('GET', '/casos'),
  mapa: () => pedir('GET', '/mapa'),
  abrirCaso: (caso) => pedir('POST', `/casos/${caso}/abrir`),
  treinar: (caso, ordem) => pedir('POST', `/casos/${caso}/fases/${ordem}/treino`),
  /** Uma página do ranking do caso: depoisDe = 10 traz da 11ª colocação em diante. */
  ranking: (depoisDe = 0, caso = 1) => pedir('GET', `/ranking?caso=${caso}${depoisDe > 0 ? `&depois-de=${depoisDe}` : ''}`),
  rankingGeral: (depoisDe = 0) => pedir('GET', depoisDe > 0 ? `/ranking/geral?depois-de=${depoisDe}` : '/ranking/geral'),
};
