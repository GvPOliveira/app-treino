// Service worker do AryFit. Fica na raiz pra valer pro site inteiro e roda à parte da página,
// mesmo com o app fechado. Cuida de três coisas:
//
// 1. Telas: guarda os arquivos do app (HTML, CSS, JS, imagens) no celular. O app abre
//    na hora, sem esperar a internet, e abre mesmo sem sinal.
// 2. Dados: as respostas da API (GET) também ficam guardadas. Sem internet, a página
//    recebe a última resposta salva, marcada com o cabeçalho X-Salvo-Em.
// 3. Notificações de descanso (mais abaixo).
//
// VERSAO e ARQUIVOS são preenchidos pelo backend ao entregar este arquivo
// (ServiceWorkerController). Aberto direto, sem o backend, ficam vazios e o cache não liga.

const VERSAO = /*VERSAO*/null;
const ARQUIVOS = /*ARQUIVOS*/[];

const CACHE_TELAS = `aryfit-telas-${VERSAO}`;
const CACHE_DADOS = "aryfit-dados"; // o mesmo nome é apagado pelo js/offline.js ao entrar e ao sair
const ESPERA_DA_REDE_MS = 4000;     // depois disso, sem resposta, usa o que está salvo

self.addEventListener("install", (ev) => {
  // Baixa todos os arquivos da versão nova. "reload" ignora o cache HTTP do navegador.
  // Se algum falhar, a instalação falha e o celular continua com a versão anterior, inteira.
  ev.waitUntil((async () => {
    if (VERSAO) {
      const cache = await caches.open(CACHE_TELAS);
      await cache.addAll(ARQUIVOS.map((arquivo) => new Request(arquivo, { cache: "reload" })));
    }
    await self.skipWaiting(); // a versão nova assume já, sem esperar fechar o app
  })());
});

self.addEventListener("activate", (ev) => {
  ev.waitUntil((async () => {
    // Apaga as telas de versões antigas
    for (const nome of await caches.keys()) {
      if (nome.startsWith("aryfit-telas-") && nome !== CACHE_TELAS) await caches.delete(nome);
    }
    await self.clients.claim();
  })());
});

self.addEventListener("fetch", (ev) => {
  const req = ev.request;
  const url = new URL(req.url);
  if (!VERSAO || req.method !== "GET" || url.origin !== self.location.origin) return; // segue normal, pela rede

  if (url.pathname.startsWith("/api/")) {
    if (url.pathname.endsWith("/pdf")) return; // arquivo grande e sempre novo: não guarda
    ev.respondWith(redePrimeiro(ev));
  } else {
    ev.respondWith(cachePrimeiro(req, url));
  }
});

// Telas: do cache, na hora. A versão nova chega quando o backend muda e este arquivo junto.
async function cachePrimeiro(req, url) {
  const caminho = url.pathname.endsWith("/") ? `${url.pathname}index.html` : url.pathname;
  // ignoreSearch: treino.html?id=2 usa o mesmo arquivo que treino.html
  const salvo = await caches.match(new URL(caminho, self.location.origin), { cacheName: CACHE_TELAS, ignoreSearch: true });
  return salvo || fetch(req);
}

// Dados: da rede, que é o mais novo. Se a rede falhar ou demorar, a última resposta salva.
async function redePrimeiro(ev) {
  const req = ev.request;
  const salvo = await caches.match(req, { cacheName: CACHE_DADOS });

  const daRede = fetch(req).then(async (res) => {
    // O Spring Security marca toda resposta da API com "Cache-Control: no-store", pensando em
    // caches compartilhados (proxy, navegador de computador público). Este cache é outro caso:
    // fica só neste celular e é apagado ao entrar e ao sair (js/offline.js). Por isso guarda mesmo assim.
    if (res.status === 200) {
      const cache = await caches.open(CACHE_DADOS);
      await cache.put(req, await comCabecalho(res.clone(), "X-Salvo-Em", new Date().toISOString()));
    }
    return res;
  });
  ev.waitUntil(daRede.catch(() => {})); // mesmo se a página já recebeu o salvo, a resposta nova atualiza o cache

  if (!salvo) return daRede; // nunca guardou: só resta esperar a rede (ou dar erro)

  const esgotou = new Promise((resolve) => setTimeout(resolve, ESPERA_DA_REDE_MS, "esgotou"));
  try {
    const resposta = await Promise.race([daRede, esgotou]);
    if (resposta !== "esgotou") return resposta;
  } catch { /* sem rede */ }
  return marcarComoSalvo(salvo);
}

async function comCabecalho(res, nome, valor) {
  const headers = new Headers(res.headers);
  headers.set(nome, valor);
  return new Response(await res.blob(), { status: res.status, statusText: res.statusText, headers });
}

// A página só sabe que é um dado antigo se o cabeçalho X-Usado-Sem-Rede vier junto
const marcarComoSalvo = (res) => comCabecalho(res, "X-Usado-Sem-Rede", "1");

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
