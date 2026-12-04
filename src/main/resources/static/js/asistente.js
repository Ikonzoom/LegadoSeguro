// Asistente virtual de LegadoSeguro (igual que la versión web): preguntas frecuentes sobre la plataforma.
// Busca en la guía del sistema (/asistente/...), sin servicios externos.
(() => {
  const escapar = t => String(t).replace(/[&<>"]/g, c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;' }[c]));

  const caja = document.createElement('div');
  caja.className = 'asistente';
  caja.innerHTML = `
    <section id="panel-asistente" class="panel" aria-label="Asistente virtual" hidden>
      <header>
        <div>
          <strong>Asistente virtual</strong>
          <span>Orientación general sobre LegadoSeguro</span>
        </div>
        <button type="button" class="cerrar" aria-label="Cerrar el asistente">×</button>
      </header>
      <div class="historial" role="log" aria-live="polite" aria-label="Conversación"></div>
      <p class="aviso">Es orientación general: no reemplaza a un abogado. No escribas datos personales.</p>
      <form class="entrada">
        <input type="text" name="q" maxlength="300" placeholder="Escribe tu pregunta…" aria-label="Tu pregunta" autocomplete="off">
        <button type="submit" class="enviar">Enviar</button>
      </form>
    </section>
    <button type="button" class="abrir" aria-controls="panel-asistente" aria-expanded="false" aria-label="Asistente virtual">
      <svg viewBox="0 0 24 24" width="26" height="26" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
        <path d="M21 11.5a8.38 8.38 0 0 1-.9 3.8 8.5 8.5 0 0 1-7.6 4.7 8.38 8.38 0 0 1-3.8-.9L3 21l1.9-5.7a8.38 8.38 0 0 1-.9-3.8 8.5 8.5 0 0 1 4.7-7.6 8.38 8.38 0 0 1 3.8-.9h.5a8.48 8.48 0 0 1 8 8v.5z"/>
      </svg>
    </button>`;
  document.body.appendChild(caja);

  const panel = caja.querySelector('.panel');
  const abrir = caja.querySelector('.abrir');
  const historial = caja.querySelector('.historial');
  const form = caja.querySelector('form');

  function burbuja(autor, html, sugerencias) {
    const b = document.createElement('div');
    b.className = 'burbuja ' + autor;
    b.innerHTML = html;
    if (sugerencias && sugerencias.length) {
      const cont = document.createElement('div');
      cont.className = 'sugerencias';
      sugerencias.forEach(s => {
        const chip = document.createElement('button');
        chip.type = 'button';
        chip.className = 'chip';
        chip.textContent = s.tema;
        chip.addEventListener('click', () => elegir(s));
        cont.appendChild(chip);
      });
      b.appendChild(cont);
    }
    historial.appendChild(b);
    historial.scrollTop = historial.scrollHeight;
    return b;
  }

  async function elegir(s) {
    burbuja('yo', escapar(s.tema));
    const r = await fetch('/asistente/temas/' + s.id).catch(() => null);
    if (r && r.ok) {
      const t = await r.json();
      burbuja('bot', `<strong>${escapar(t.tema)}</strong><p>${escapar(t.contenido)}</p>`);
    } else {
      burbuja('bot', '<p>No pude responder ahora. Inténtalo en un momento.</p>');
    }
  }

  let iniciado = false;
  async function iniciar() {
    if (iniciado) return;
    iniciado = true;
    const r = await fetch('/asistente/temas').catch(() => null);
    const temas = r && r.ok ? (await r.json()).slice(0, 6) : [];
    burbuja('bot', '<p>¡Hola! Soy el asistente de LegadoSeguro. Pregúntame cómo funciona la plataforma o elige un tema.</p>', temas);
  }

  function alternar(mostrar) {
    panel.hidden = !mostrar;
    abrir.setAttribute('aria-expanded', String(mostrar));
    if (mostrar) { iniciar(); form.q.focus(); }
  }
  abrir.addEventListener('click', () => alternar(panel.hidden));
  caja.querySelector('.cerrar').addEventListener('click', () => { alternar(false); abrir.focus(); });

  form.addEventListener('submit', async e => {
    e.preventDefault();
    const q = form.q.value.trim();
    if (q.length < 3) return;
    burbuja('yo', escapar(q));
    form.q.value = '';
    const pensando = burbuja('bot', '<p>Escribiendo…</p>');
    const r = await fetch('/asistente/buscar?q=' + encodeURIComponent(q)).catch(() => null);
    const d = r && r.ok ? await r.json().catch(() => null) : null;
    pensando.remove();
    if (!d) { burbuja('bot', '<p>No pude responder ahora. Inténtalo en un momento.</p>'); return; }
    if (!d.respuesta) {
      burbuja('bot', '<p>No encontré ese tema. Prueba con otras palabras: herederos, inactividad, activos, plan, documentos…</p>');
      return;
    }
    burbuja('bot', `<strong>${escapar(d.respuesta.tema)}</strong><p>${escapar(d.respuesta.contenido)}</p>`, d.relacionados || []);
  });
})();
