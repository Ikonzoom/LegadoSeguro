// Service worker de LegadoSeguro: hace la app instalable (PWA) y muestra las notificaciones push
// aunque la página esté cerrada. Al tocar el aviso abre (o enfoca) la pantalla indicada.
self.addEventListener('install', () => self.skipWaiting());
self.addEventListener('activate', e => e.waitUntil(self.clients.claim()));

self.addEventListener('push', evento => {
  let datos = {};
  try { datos = evento.data ? evento.data.json() : {}; } catch { datos = { body: evento.data?.text() }; }
  evento.waitUntil(self.registration.showNotification(datos.title || 'LegadoSeguro', {
    body: datos.body || '',
    icon: '/icons/icono-192.png',
    badge: '/icons/icono-96.png',
    lang: 'es-PE',
    data: { url: datos.url || '/' }
  }));
});

self.addEventListener('notificationclick', evento => {
  evento.notification.close();
  const url = evento.notification.data?.url || '/';
  evento.waitUntil(clients.matchAll({ type: 'window', includeUncontrolled: true }).then(ventanas => {
    for (const v of ventanas) {
      if ('focus' in v) { v.navigate(url); return v.focus(); }
    }
    return clients.openWindow(url);
  }));
});

// Necesario para que el navegador ofrezca instalar la app
self.addEventListener('fetch', () => {});
