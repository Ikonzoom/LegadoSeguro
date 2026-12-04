// Asistente virtual de LegadoSeguro: preguntas frecuentes (busca en la guía del sistema, sin servicios externos).
(() => {
  const boton = document.createElement('button');
  boton.className = 'asistente-boton';
  boton.type = 'button';
  boton.setAttribute('aria-label', 'Abrir el asistente virtual');
  boton.textContent = '?';
  const panel = document.createElement('section');
  panel.className = 'asistente-panel';
  panel.hidden = true;
  panel.setAttribute('aria-label', 'Asistente virtual');
  panel.innerHTML = `
    <header><strong>Asistente LegadoSeguro</strong><button type="button" class="cerrar" aria-label="Cerrar">×</button></header>
    <div class="mensajes" aria-live="polite"><p class="bot">¡Hola! Pregúntame cómo funciona LegadoSeguro o elige un tema.</p><div class="temas"></div></div>
    <form><input name="q" maxlength="300" placeholder="Escribe tu pregunta…" autocomplete="off" required><button>Enviar</button></form>
    <small>Orientación general, no es asesoría legal.</small>`;
  document.body.append(boton, panel);
  const mensajes = panel.querySelector('.mensajes');

  const agregar = (clase, html) => {
    const p = document.createElement('div');
    p.className = clase;
    p.innerHTML = html;
    mensajes.appendChild(p);
    mensajes.scrollTop = mensajes.scrollHeight;
  };
  const escapar = t => t.replace(/[&<>"]/g, c => ({'&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;'}[c]));
  const verTema = async id => {
    const r = await fetch('/asistente/temas/' + id);
    if (r.ok) { const t = await r.json(); agregar('bot', `<strong>${escapar(t.tema)}</strong><br>${escapar(t.contenido)}`); }
  };
  const botonesTemas = (lista, destino) => lista.forEach(t => {
    const b = document.createElement('button');
    b.type = 'button';
    b.className = 'tema';
    b.textContent = t.tema;
    b.onclick = () => { agregar('yo', escapar(t.tema)); verTema(t.id); };
    destino.appendChild(b);
  });

  let cargado = false;
  boton.onclick = async () => {
    panel.hidden = !panel.hidden;
    if (!panel.hidden && !cargado) {
      cargado = true;
      const r = await fetch('/asistente/temas');
      if (r.ok) botonesTemas((await r.json()).slice(0, 6), panel.querySelector('.temas'));
    }
    if (!panel.hidden) panel.querySelector('input').focus();
  };
  panel.querySelector('.cerrar').onclick = () => { panel.hidden = true; };
  panel.querySelector('form').onsubmit = async e => {
    e.preventDefault();
    const q = e.target.q.value.trim();
    if (q.length < 3) return;
    agregar('yo', escapar(q));
    e.target.q.value = '';
    const r = await fetch('/asistente/buscar?q=' + encodeURIComponent(q));
    const d = await r.json().catch(() => null);
    if (!r.ok || !d) { agregar('bot', 'No pude responder ahora. Inténtalo en un momento.'); return; }
    if (!d.respuesta) { agregar('bot', 'No encontré ese tema. Prueba con otras palabras: herederos, inactividad, activos, plan, documentos…'); return; }
    agregar('bot', `<strong>${escapar(d.respuesta.tema)}</strong><br>${escapar(d.respuesta.contenido)}`);
    if (d.relacionados.length) {
      const cont = document.createElement('div');
      cont.className = 'bot';
      cont.innerHTML = '<small>También te puede servir:</small>';
      botonesTemas(d.relacionados, cont);
      mensajes.appendChild(cont);
    }
  };
})();
