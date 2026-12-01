// Modo claro e modo escuro. O index.html já aplica o tema antes de desenhar a
// página (a escolha guardada no navegador ou, sem escolha, a do sistema).
// Aqui ficam os botões que trocam o tema e guardam a escolha.

const CHAVE = 'detetive-sql:tema';
const COR_DA_BARRA = { escuro: '#0d1620', claro: '#e9eff3' };
const raiz = document.documentElement;

function guardar(tema) {
  try {
    localStorage.setItem(CHAVE, tema);
  } catch {
    // sem armazenamento local, a escolha vale só até fechar a página
  }
}

/** Liga todos os botões com data-alternar-tema. */
export function iniciarTema() {
  const botoes = [...document.querySelectorAll('[data-alternar-tema]')];

  const desenhar = () => {
    const proximo = raiz.dataset.tema === 'claro' ? 'modo escuro' : 'modo claro';
    for (const botao of botoes) {
      botao.title = `Mudar para o ${proximo}`;
      botao.setAttribute('aria-label', `Mudar para o ${proximo}`);
      const texto = botao.querySelector('.alternar-tema__texto');
      if (texto) texto.textContent = proximo[0].toUpperCase() + proximo.slice(1);
    }
    document.querySelector('meta[name="theme-color"]')
      ?.setAttribute('content', COR_DA_BARRA[raiz.dataset.tema] ?? COR_DA_BARRA.escuro);
  };

  for (const botao of botoes) {
    botao.addEventListener('click', () => {
      raiz.dataset.tema = raiz.dataset.tema === 'claro' ? 'escuro' : 'claro';
      guardar(raiz.dataset.tema);
      desenhar();
    });
  }
  desenhar();
}
