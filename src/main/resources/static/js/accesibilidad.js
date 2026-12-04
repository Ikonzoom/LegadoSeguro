// Accesibilidad de LegadoSeguro (igual que la versión web): tema claro u oscuro, tamaño de letra, alto contraste
// y lectura en voz alta. Las preferencias se guardan en el navegador y se aplican sobre <html> en todas las pantallas.
(() => {
  const CLAVE = 'lg_accesibilidad';
  const ESCALAS = [100, 115, 130, 150];
  const raiz = document.documentElement;
  const voz = 'speechSynthesis' in window;
  let estado = leer();
  let leyendo = false;
  let panel = null;

  function leer() {
    try {
      const g = JSON.parse(localStorage.getItem(CLAVE) || 'null');
      if (g) {
        return { tema: g.tema === 'oscuro' ? 'oscuro' : 'claro', escala: ESCALAS.includes(g.escala) ? g.escala : 100, contrasteAlto: g.contrasteAlto === true };
      }
    } catch (e) { /* sin preferencias guardadas */ }
    // Primera vez: se respeta la preferencia del sistema operativo
    return {
      tema: matchMedia('(prefers-color-scheme: dark)').matches ? 'oscuro' : 'claro',
      escala: 100,
      contrasteAlto: matchMedia('(prefers-contrast: more)').matches
    };
  }

  function aplicar() {
    raiz.setAttribute('data-tema', estado.tema);
    raiz.setAttribute('data-bs-theme', estado.tema === 'oscuro' ? 'dark' : 'light');
    raiz.setAttribute('data-contraste', estado.contrasteAlto ? 'alto' : 'normal');
    raiz.style.fontSize = estado.escala + '%';
    try { localStorage.setItem(CLAVE, JSON.stringify(estado)); } catch (e) { /* solo dura esta visita */ }
    pintar();
  }

  // Se aplica de inmediato (antes de dibujar la página) para que no parpadee el tema
  aplicar();

  // Lectura en voz alta por trozos (los navegadores cortan los textos largos)
  function dividir(texto) {
    const trozos = [];
    let actual = '';
    for (const frase of texto.match(/[^.!?\n]+[.!?\n]*/g) || []) {
      if ((actual + frase).length > 200 && actual) { trozos.push(actual); actual = ''; }
      actual += frase;
    }
    if (actual.trim()) trozos.push(actual);
    return trozos;
  }

  function detenerLectura() {
    if (voz) speechSynthesis.cancel();
    leyendo = false;
    pintar();
  }

  function leerPagina() {
    if (!voz) return;
    if (leyendo) { detenerLectura(); return; }
    const zona = document.querySelector('main') || document.body;
    const texto = zona.innerText.trim();
    if (!texto) return;
    const voces = speechSynthesis.getVoices().filter(v => v.lang.toLowerCase().startsWith('es'));
    const elegida = voces.find(v => v.localService) || voces[0];
    const trozos = dividir(texto.slice(0, 4000));
    leyendo = true;
    pintar();
    trozos.forEach((t, i) => {
      const dicho = new SpeechSynthesisUtterance(t);
      dicho.lang = elegida ? elegida.lang : 'es-ES';
      if (elegida) dicho.voice = elegida;
      if (i === trozos.length - 1) dicho.onend = () => { leyendo = false; pintar(); };
      dicho.onerror = () => { leyendo = false; pintar(); };
      speechSynthesis.speak(dicho);
    });
  }

  function pintar() {
    if (!panel) return;
    panel.querySelectorAll('[data-tema-opcion]').forEach(b => {
      const activo = b.dataset.temaOpcion === estado.tema;
      b.classList.toggle('activo', activo);
      b.setAttribute('aria-pressed', activo);
    });
    panel.querySelector('.valor').textContent = estado.escala + '%';
    panel.querySelector('[data-letra="-1"]').disabled = estado.escala <= ESCALAS[0];
    panel.querySelector('[data-letra="1"]').disabled = estado.escala >= ESCALAS[ESCALAS.length - 1];
    panel.querySelector('#alto-contraste').checked = estado.contrasteAlto;
    const lectura = panel.querySelector('.leer');
    if (lectura) lectura.textContent = leyendo ? 'Detener la lectura' : 'Escuchar esta pantalla';
  }

  // Enlace «Saltar al contenido» (primer elemento al usar Tab): lleva el foco al contenido principal
  function enlaceSaltar() {
    const principal = document.querySelector('main') || document.querySelector('.portal, .pg-landing');
    if (!principal || document.querySelector('.saltar')) return;
    if (!principal.id) principal.id = 'contenido-principal';
    principal.setAttribute('tabindex', '-1');
    const a = document.createElement('a');
    a.className = 'saltar';
    a.href = '#' + principal.id;
    a.textContent = 'Saltar al contenido';
    a.addEventListener('click', e => { e.preventDefault(); principal.focus(); principal.scrollIntoView(); });
    document.body.prepend(a);
  }

  function construir() {
    enlaceSaltar();
    const caja = document.createElement('div');
    caja.className = 'accesibilidad';
    caja.innerHTML = `
      <section id="panel-accesibilidad" class="panel" aria-label="Opciones de accesibilidad" hidden>
        <h2>Accesibilidad</h2>
        <div class="fila">
          <span id="etiqueta-tema">Tema</span>
          <div class="grupo" role="group" aria-labelledby="etiqueta-tema">
            <button type="button" data-tema-opcion="claro">Claro</button>
            <button type="button" data-tema-opcion="oscuro">Oscuro</button>
          </div>
        </div>
        <div class="fila">
          <span id="etiqueta-letra">Tamaño de letra</span>
          <div class="grupo" role="group" aria-labelledby="etiqueta-letra">
            <button type="button" data-letra="-1" aria-label="Reducir la letra">A−</button>
            <output class="valor" aria-live="polite">100%</output>
            <button type="button" data-letra="1" aria-label="Aumentar la letra">A+</button>
          </div>
        </div>
        <div class="fila">
          <label for="alto-contraste">Alto contraste</label>
          <input id="alto-contraste" type="checkbox" role="switch">
        </div>
        ${voz ? '<button type="button" class="ancho leer">Escuchar esta pantalla</button>' : ''}
        <button type="button" class="ancho secundario restablecer">Restablecer</button>
      </section>
      <button type="button" class="abrir" aria-controls="panel-accesibilidad" aria-expanded="false" aria-label="Opciones de accesibilidad">
        <svg viewBox="0 0 24 24" width="26" height="26" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
          <circle cx="12" cy="4.5" r="2"/><path d="M5 8l7 1.5L19 8"/><path d="M12 9.5V14l-3 6"/><path d="M12 14l3 6"/>
        </svg>
      </button>`;
    document.body.appendChild(caja);
    panel = caja.querySelector('.panel');
    const abrir = caja.querySelector('.abrir');

    abrir.addEventListener('click', () => {
      panel.hidden = !panel.hidden;
      abrir.setAttribute('aria-expanded', String(!panel.hidden));
    });
    panel.querySelectorAll('[data-tema-opcion]').forEach(b => b.addEventListener('click', () => { estado.tema = b.dataset.temaOpcion; aplicar(); }));
    panel.querySelectorAll('[data-letra]').forEach(b => b.addEventListener('click', () => {
      const i = ESCALAS.indexOf(estado.escala) + Number(b.dataset.letra);
      estado.escala = ESCALAS[Math.min(Math.max(i, 0), ESCALAS.length - 1)];
      aplicar();
    }));
    panel.querySelector('#alto-contraste').addEventListener('change', e => { estado.contrasteAlto = e.target.checked; aplicar(); });
    const lectura = panel.querySelector('.leer');
    if (lectura) lectura.addEventListener('click', leerPagina);
    panel.querySelector('.restablecer').addEventListener('click', () => { estado = { tema: 'claro', escala: 100, contrasteAlto: false }; aplicar(); });
    document.addEventListener('keydown', e => { if (e.key === 'Escape' && !panel.hidden) { panel.hidden = true; abrir.setAttribute('aria-expanded', 'false'); abrir.focus(); } });
    window.addEventListener('pagehide', detenerLectura);
    pintar();
  }

  if (document.body) construir(); else document.addEventListener('DOMContentLoaded', construir);
})();
