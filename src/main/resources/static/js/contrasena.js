// Botón con un ojo en cada campo de contraseña para mostrarla u ocultarla (en todas las pantallas).
(() => {
  const OJO = '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M1 12s4-7 11-7 11 7 11 7-4 7-11 7S1 12 1 12z"/><circle cx="12" cy="12" r="3"/></svg>';
  const OJO_TACHADO = '<svg viewBox="0 0 24 24" aria-hidden="true"><path d="M17.94 17.94A10.07 10.07 0 0 1 12 19c-7 0-11-7-11-7a18.45 18.45 0 0 1 5.06-5.94"/><path d="M9.9 4.24A9.12 9.12 0 0 1 12 4c7 0 11 7 11 7a18.5 18.5 0 0 1-2.16 3.19"/><path d="M14.12 14.12a3 3 0 1 1-4.24-4.24"/><line x1="1" y1="1" x2="23" y2="23"/></svg>';

  function agregar(campo) {
    if (campo.dataset.conOjo) return;
    campo.dataset.conOjo = '1';
    const envoltura = document.createElement('div');
    envoltura.className = 'campo-contrasena';
    campo.parentNode.insertBefore(envoltura, campo);
    envoltura.appendChild(campo);

    const boton = document.createElement('button');
    boton.type = 'button';
    boton.className = 'ver-contrasena';
    const pintar = () => {
      const visible = campo.type === 'text';
      boton.innerHTML = visible ? OJO_TACHADO : OJO;
      boton.setAttribute('aria-label', visible ? 'Ocultar contraseña' : 'Mostrar contraseña');
      boton.title = visible ? 'Ocultar contraseña' : 'Mostrar contraseña';
      boton.setAttribute('aria-pressed', String(visible));
    };
    boton.addEventListener('click', () => {
      campo.type = campo.type === 'password' ? 'text' : 'password';
      pintar();
      campo.focus();
    });
    // Al enviar el formulario la contraseña vuelve a ocultarse (el navegador no la guarda como texto visible)
    if (campo.form) campo.form.addEventListener('submit', () => { campo.type = 'password'; pintar(); });
    pintar();
    envoltura.appendChild(boton);
  }

  const iniciar = () => document.querySelectorAll('input[type=password]').forEach(agregar);
  if (document.readyState === 'loading') document.addEventListener('DOMContentLoaded', iniciar); else iniciar();
})();
