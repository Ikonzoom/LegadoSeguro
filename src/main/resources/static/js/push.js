// Registra el service worker (app instalable) y activa/desactiva las notificaciones push en este dispositivo.
if ('serviceWorker' in navigator) navigator.serviceWorker.register('/sw.js');

const aBytes = base64 => {
  const relleno = '='.repeat((4 - base64.length % 4) % 4);
  const b = atob((base64 + relleno).replace(/-/g, '+').replace(/_/g, '/'));
  return Uint8Array.from([...b].map(c => c.charCodeAt(0)));
};

document.querySelectorAll('[data-push]').forEach(async boton => {
  const aviso = boton.parentElement.querySelector('.aviso-push');
  if (!('serviceWorker' in navigator) || !('PushManager' in window)) {
    boton.hidden = true;
    if (aviso) aviso.textContent = 'Este navegador no admite notificaciones push.';
    return;
  }
  const clave = await fetch('/push/clave').then(r => r.json()).catch(() => ({}));
  if (!clave.clave) { boton.hidden = true; if (aviso) aviso.textContent = 'Las notificaciones push no están configuradas.'; return; }
  const registro = await navigator.serviceWorker.ready;
  const pintar = s => { boton.textContent = s ? 'Desactivar notificaciones en este dispositivo' : 'Activar notificaciones en este dispositivo'; };
  pintar(await registro.pushManager.getSubscription());
  const cabeceras = { 'Content-Type': 'application/json', [boton.dataset.csrfHeader]: boton.dataset.csrf };
  boton.onclick = async () => {
    const actual = await registro.pushManager.getSubscription();
    if (actual) {
      await fetch(boton.dataset.push + '/quitar', { method: 'POST', headers: cabeceras, body: JSON.stringify({ endpoint: actual.endpoint }) });
      await actual.unsubscribe();
      pintar(null);
      if (aviso) aviso.textContent = 'Notificaciones desactivadas.';
      return;
    }
    if (await Notification.requestPermission() !== 'granted') { if (aviso) aviso.textContent = 'No diste permiso para las notificaciones.'; return; }
    const s = await registro.pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: aBytes(clave.clave) });
    const r = await fetch(boton.dataset.push + '/suscribir', { method: 'POST', headers: cabeceras, body: JSON.stringify(s.toJSON()) });
    pintar(s);
    if (aviso) aviso.textContent = r.ok ? '✓ Te avisaremos en este dispositivo.' : 'No se pudo activar.';
  };
});
