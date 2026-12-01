// Efeitos que só enfeitam: a história datilografada na abertura.
// O texto inteiro já está na página desde o começo (transparente até ser
// "datilografado"), então nada pula de lugar e o leitor de tela lê tudo.

/** true quando a pessoa pediu ao sistema para reduzir as animações. */
export const semMovimento = () => window.matchMedia('(prefers-reduced-motion: reduce)').matches;

/**
 * Datilografa os parágrafos de container, letra por letra. O botão pular,
 * um toque no texto ou qualquer tecla mostram tudo de uma vez.
 */
export function datilografar(container, pular, { msPorLetra = 12, pausa = 320 } = {}) {
  if (semMovimento()) return;

  let inicio = 0;
  const partes = [...container.querySelectorAll('p')].map((paragrafo) => {
    const texto = paragrafo.textContent;
    const feito = document.createTextNode('');
    const resto = document.createElement('span');
    resto.className = 'por-digitar';
    resto.textContent = texto;
    paragrafo.replaceChildren(feito, resto);
    const parte = { paragrafo, texto, feito, resto, inicio };
    inicio += texto.length * msPorLetra + pausa;
    return parte;
  });
  if (partes.length === 0) return;
  const duracao = inicio - pausa;

  const cursor = document.createElement('span');
  cursor.className = 'cursor-digitacao';
  cursor.setAttribute('aria-hidden', 'true');

  // Cada parágrafo começa num horário; a cada quadro, cada um mostra as
  // letras que já deu tempo de bater.
  const desenhar = (decorrido) => {
    let atual = partes[0];
    for (const parte of partes) {
      const letras = Math.min(parte.texto.length, Math.max(0, Math.floor((decorrido - parte.inicio) / msPorLetra)));
      if (parte.feito.length !== letras) {
        parte.feito.data = parte.texto.slice(0, letras);
        parte.resto.textContent = parte.texto.slice(letras);
      }
      if (decorrido >= parte.inicio) atual = parte;
    }
    if (cursor.nextSibling !== atual.resto) atual.paragrafo.insertBefore(cursor, atual.resto);
  };

  let comeco;
  let quadro = 0;
  let terminou = false;
  const passo = (agora) => {
    comeco ??= agora;
    const decorrido = agora - comeco;
    desenhar(decorrido);
    if (decorrido < duracao) quadro = requestAnimationFrame(passo);
    else terminar();
  };

  function terminar() {
    if (terminou) return;
    terminou = true;
    cancelAnimationFrame(quadro);
    for (const parte of partes) parte.paragrafo.textContent = parte.texto;
    pular.hidden = true;
    container.removeEventListener('click', terminar);
    document.removeEventListener('keydown', terminar);
  }

  pular.hidden = false;
  pular.addEventListener('click', terminar, { once: true });
  container.addEventListener('click', terminar);
  document.addEventListener('keydown', terminar);
  quadro = requestAnimationFrame(passo);
}
