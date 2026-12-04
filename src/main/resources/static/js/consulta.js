// Autocompletar con RENIEC (nombres por DNI) y SUNAT (razón social por RUC). Usa el servicio apiperu.dev del servidor.
document.querySelectorAll('[data-buscar-dni]').forEach(boton => {
  boton.addEventListener('click', async () => {
    const f = boton.closest('form');
    const dni = f.querySelector(boton.dataset.buscarDni).value.trim();
    const aviso = f.querySelector('.aviso-consulta');
    if (!/^\d{8}$/.test(dni)) { aviso.textContent = 'Escribe un DNI de 8 dígitos'; return; }
    aviso.textContent = 'Buscando en RENIEC…';
    const r = await fetch('/consulta/dni/' + dni);
    const d = await r.json().catch(() => ({}));
    if (!r.ok) { aviso.textContent = d.error || 'No se pudo consultar'; return; }
    f.querySelector('[name=nombres]').value = d.nombres;
    f.querySelector('[name=apellidos]').value = d.apellidos;
    aviso.textContent = '✓ Datos de RENIEC';
  });
});
document.querySelectorAll('[data-buscar-ruc]').forEach(boton => {
  boton.addEventListener('click', async () => {
    const f = boton.closest('form');
    const ruc = f.querySelector('[name=ruc]').value.trim();
    const aviso = f.querySelector('.aviso-consulta');
    if (!/^\d{11}$/.test(ruc)) { aviso.textContent = 'Escribe un RUC de 11 dígitos'; return; }
    aviso.textContent = 'Buscando en SUNAT…';
    const r = await fetch('/consulta/ruc/' + ruc);
    const d = await r.json().catch(() => ({}));
    if (!r.ok) { aviso.textContent = d.error || 'No se pudo consultar'; return; }
    f.querySelector('[name=razonSocial]').value = d.razonSocial;
    aviso.textContent = '✓ ' + d.estado + ' · ' + d.condicion;
  });
});
