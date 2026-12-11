// Validación inmediata de los formularios (igual que en LegadoSeguro JS): cada campo se revisa al salir de él y,
// al pulsar Guardar, todos a la vez. El mensaje aparece junto al campo y lo escrito se conserva.
// El servidor vuelve a validar todo (anotaciones de los DTO): esto solo ayuda al usuario a corregir antes.
// Reglas, con atributos en el <input>:
//   data-requerido="mensaje"           campo obligatorio
//   data-patron="\d{8}" data-patron-msg   formato (expresión regular completa)
//   type="email" (data-correo-msg)     correo con formato válido
//   data-min="8" data-min-msg          longitud mínima
//   data-igual="#password" data-igual-msg  debe coincidir con otro campo
(() => {
  const CORREO = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

  function error(c) {
    const v = c.value.trim();
    if (c.dataset.requerido !== undefined && !v) return c.dataset.requerido || 'Este campo es obligatorio';
    if (!v) return '';
    if (c.dataset.patron && !new RegExp('^(?:' + c.dataset.patron + ')$').test(v)) return c.dataset.patronMsg || 'El formato no es válido';
    if (c.type === 'email' && !CORREO.test(v)) return c.dataset.correoMsg || 'Ingresa un correo válido';
    if (c.dataset.min && c.value.length < Number(c.dataset.min)) return c.dataset.minMsg || 'Es demasiado corto';
    if (c.dataset.igual) {
      const otro = document.querySelector(c.dataset.igual);
      if (otro && otro.value !== c.value) return c.dataset.igualMsg || 'Los valores no coinciden';
    }
    return '';
  }

  // Caja del mensaje: la del servidor si ya existe; si no, se crea una debajo del campo
  function caja(c) {
    if (c._caja) return c._caja;
    const contenedor = c.parentElement.matches('.campo-contrasena, .input-group, .fila-dni') ? c.parentElement : c;
    let d = contenedor.matches('.input-group') ? contenedor.querySelector('.invalid-feedback') : null;
    if (!d && contenedor.nextElementSibling && contenedor.nextElementSibling.matches('.invalid-feedback')) d = contenedor.nextElementSibling;
    if (!d) {
      d = document.createElement('div');
      d.className = 'invalid-feedback';
      contenedor.insertAdjacentElement('afterend', d);
    }
    d.setAttribute('aria-live', 'polite');
    if (!d.id) d.id = 'error-' + (c.id || c.name);
    c.setAttribute('aria-describedby', d.id);
    c._caja = d;
    return d;
  }

  function revisar(c) {
    const msg = error(c);
    const d = caja(c);
    c.classList.toggle('is-invalid', !!msg);
    c.setAttribute('aria-invalid', String(!!msg));
    // Si el campo se corrigió, también se borra el mensaje que había puesto el servidor
    d.textContent = msg;
    d.classList.toggle('d-block', !!msg);
    return !msg;
  }

  function iniciar(form) {
    const campos = [...form.querySelectorAll('[data-requerido], [data-patron], [data-min], [data-igual], input[type=email]')]
      .filter(c => !c.form || c.form === form);
    campos.forEach(c => {
      c.addEventListener('blur', () => revisar(c));
      c.addEventListener('input', () => { if (c.classList.contains('is-invalid')) revisar(c); });
    });
    form.addEventListener('submit', e => {
      const malos = campos.filter(c => !c.disabled && !c.readOnly && !revisar(c));
      if (malos.length) {
        e.preventDefault();
        malos[0].focus();
      }
    });
  }

  const arrancar = () => document.querySelectorAll('form[data-validar]').forEach(iniciar);
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', arrancar); else arrancar();
})();
