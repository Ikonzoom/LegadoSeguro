// Tarjeta «Notificaciones y app» (como en la versión web): registra el service worker (app instalable),
// activa o desactiva las notificaciones push de este dispositivo, envía una prueba y ofrece instalar la app.
if ('serviceWorker' in navigator) navigator.serviceWorker.register('/sw.js');

let pedidoInstalar = null;
window.addEventListener('beforeinstallprompt', e => {
  e.preventDefault();
  pedidoInstalar = e;
  document.querySelectorAll('[data-avisos] .instalar').forEach(b => { b.hidden = false; });
});
window.addEventListener('appinstalled', () => {
  pedidoInstalar = null;
  document.querySelectorAll('[data-avisos] .instalar').forEach(b => { b.hidden = true; });
});

const aBytes = base64 => {
  const relleno = '='.repeat((4 - base64.length % 4) % 4);
  const b = atob((base64 + relleno).replace(/-/g, '+').replace(/_/g, '/'));
  return Uint8Array.from([...b].map(c => c.charCodeAt(0)));
};

document.querySelectorAll('[data-avisos]').forEach(async tarjeta => {
  const ruta = tarjeta.dataset.push;
  const cabeceras = { 'Content-Type': 'application/json', [tarjeta.dataset.csrfHeader]: tarjeta.dataset.csrf };
  const aviso = tarjeta.querySelector('.aviso-push');
  const estado = tarjeta.querySelector('.descripcion-avisos');
  const b = {
    activar: tarjeta.querySelector('.activar'),
    probar: tarjeta.querySelector('.probar'),
    desactivar: tarjeta.querySelector('.desactivar'),
    instalar: tarjeta.querySelector('.instalar')
  };
  const decir = (texto, ok) => { aviso.textContent = texto; aviso.className = 'aviso-push ' + (ok ? 'ok' : 'mal'); };
  const ocupado = si => Object.values(b).forEach(x => { x.disabled = si; });

  b.instalar.hidden = !pedidoInstalar;
  b.instalar.onclick = async () => {
    if (!pedidoInstalar) return;
    pedidoInstalar.prompt();
    await pedidoInstalar.userChoice.catch(() => null);
    pedidoInstalar = null;
    b.instalar.hidden = true;
  };

  if (!('serviceWorker' in navigator) || !('PushManager' in window) || !('Notification' in window)) {
    estado.textContent = 'Las notificaciones funcionan en la app publicada (o instalada) desde un navegador compatible.';
    return;
  }
  const clave = await fetch('/push/clave').then(r => r.json()).catch(() => ({}));
  if (!clave.clave) { estado.textContent = 'Las notificaciones push no están configuradas en el servidor.'; return; }
  const registro = await navigator.serviceWorker.ready;

  const mostrar = activas => {
    b.activar.hidden = activas;
    b.probar.hidden = !activas;
    b.desactivar.hidden = !activas;
    if (activas) estado.textContent = 'Este dispositivo recibe los avisos, aunque la app esté cerrada.';
  };
  const actual = await registro.pushManager.getSubscription();
  mostrar(!!actual);
  // Mantiene al servidor al día con este dispositivo (por si cambió la sesión)
  if (actual) fetch(ruta + '/suscribir', { method: 'POST', headers: cabeceras, body: JSON.stringify(actual.toJSON()) }).catch(() => null);

  b.activar.onclick = async () => {
    ocupado(true);
    b.activar.textContent = 'Activando...';
    try {
      if (await Notification.requestPermission() !== 'granted') {
        decir('El navegador tiene bloqueadas las notificaciones de este sitio: habilítalas en el candado junto a la dirección.', false);
        return;
      }
      const s = await registro.pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: aBytes(clave.clave) });
      const r = await fetch(ruta + '/suscribir', { method: 'POST', headers: cabeceras, body: JSON.stringify(s.toJSON()) });
      if (!r.ok) throw new Error();
      mostrar(true);
      decir('✓ Te avisaremos en este dispositivo.', true);
    } catch (e) {
      decir('No se pudo completar. Intenta de nuevo.', false);
    } finally {
      b.activar.textContent = 'Activar notificaciones';
      ocupado(false);
    }
  };

  b.probar.onclick = async () => {
    ocupado(true);
    try {
      const r = await fetch(ruta + '/prueba', { method: 'POST', headers: cabeceras });
      const d = await r.json().catch(() => ({}));
      decir(d.mensaje || (r.ok ? 'Prueba enviada.' : 'No se pudo enviar la prueba.'), r.ok);
    } catch (e) {
      decir('No se pudo enviar la prueba.', false);
    } finally {
      ocupado(false);
    }
  };

  b.desactivar.onclick = async () => {
    ocupado(true);
    try {
      const s = await registro.pushManager.getSubscription();
      if (s) {
        await fetch(ruta + '/quitar', { method: 'POST', headers: cabeceras, body: JSON.stringify({ endpoint: s.endpoint }) });
        await s.unsubscribe();
      }
      mostrar(false);
      decir('Notificaciones desactivadas en este dispositivo.', true);
    } catch (e) {
      decir('No se pudo completar. Intenta de nuevo.', false);
    } finally {
      ocupado(false);
    }
  };
});
