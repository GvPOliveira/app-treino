// Service worker do AryFit: só cuida das notificações (não guarda páginas em cache).
// Fica na raiz pra valer pro site inteiro. Roda mesmo com o app fechado ou a tela
// bloqueada: o celular acorda ele quando chega uma notificação.

self.addEventListener("install", () => self.skipWaiting());
self.addEventListener("activate", (ev) => ev.waitUntil(self.clients.claim()));

// Chegou uma notificação do backend (já decifrada pelo navegador): mostra.
// No iPhone toda notificação recebida precisa aparecer; não existe aviso "silencioso".
self.addEventListener("push", (ev) => {
  let dados = {};
  try {
    dados = ev.data ? ev.data.json() : {};
  } catch { /* conteúdo inesperado: mostra o padrão */ }
  ev.waitUntil(self.registration.showNotification(dados.titulo || "AryFit", {
    body: dados.mensagem || "",
    icon: "img/icon-192.png",
    tag: "descanso",   // um aviso novo substitui o anterior, em vez de empilhar
    renotify: true,    // e toca de novo mesmo substituindo
    vibrate: [200, 100, 200],
    data: { url: dados.url || "index.html" },
  }));
});

// Tocou na notificação: volta pro treino (usa a janela aberta, se tiver)
self.addEventListener("notificationclick", (ev) => {
  ev.notification.close();
  const destino = new URL(ev.notification.data?.url || "index.html", self.registration.scope);
  ev.waitUntil((async () => {
    const janelas = await self.clients.matchAll({ type: "window", includeUncontrolled: true });
    const aberta = janelas.find((j) => new URL(j.url).pathname === destino.pathname);
    if (aberta) return aberta.focus();
    return self.clients.openWindow(destino.href);
  })());
});
