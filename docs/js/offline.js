// App sem internet: liga o service worker (sw.js) e mostra o aviso quando a página
// está usando dados salvos no celular em vez de dados novos do servidor.
//
// O sw.js guarda as telas e as respostas da API. Este arquivo é o lado da página:
// registra o sw.js, apaga os dados salvos ao entrar e ao sair (o celular pode ser
// usado por duas contas) e avisa quando o que aparece na tela pode estar desatualizado.

import { USE_MOCK } from "./config.js";

const CACHE_DADOS = "aryfit-dados"; // o mesmo nome do sw.js

// No modo demonstração não existe backend: nada pra guardar
if (!USE_MOCK && "serviceWorker" in navigator) {
  navigator.serviceWorker.register(new URL("../sw.js", import.meta.url), { type: "classic" })
    .catch(() => { /* navegador sem suporte ou modo privado: o app funciona normal, só sem cache */ });
}

// Ao entrar e ao sair: os dados salvos são da conta que estava logada
export async function limparDadosSalvos() {
  try {
    if ("caches" in window) await caches.delete(CACHE_DADOS);
  } catch { /* sem cache: nada a apagar */ }
}

let aviso = null;

// Chamado pelo api.js quando a resposta veio do cache (cabeçalho X-Usado-Sem-Rede)
export function avisarSemInternet(salvoEm) {
  if (aviso) return;
  aviso = document.createElement("button");
  aviso.type = "button";
  aviso.className = "aviso-offline";
  aviso.setAttribute("role", "status");
  aviso.textContent = `Sem internet. Mostrando o que foi salvo ${quandoFoiSalvo(salvoEm)}.`;
  aviso.addEventListener("click", () => location.reload());
  // No topo do cabeçalho: aparece em qualquer tela sem empurrar o resto do layout
  const cabecalho = document.querySelector(".app-header");
  if (cabecalho) cabecalho.prepend(aviso);
  else document.body.prepend(aviso);
}

// Chegou uma resposta nova do servidor: o que está na tela não é mais o salvo
export function avisarDadosNovos() {
  aviso?.remove();
  aviso = null;
}

window.addEventListener("online", () => {
  if (aviso) aviso.textContent = "A internet voltou. Toque aqui para atualizar.";
});

function quandoFoiSalvo(iso) {
  const d = new Date(iso);
  if (Number.isNaN(d.getTime())) return "antes";
  const hora = `${d.getHours()}h${String(d.getMinutes()).padStart(2, "0")}`;
  const hoje = new Date().toDateString() === d.toDateString();
  return hoje ? `hoje às ${hora}` : `em ${String(d.getDate()).padStart(2, "0")}/${String(d.getMonth() + 1).padStart(2, "0")} às ${hora}`;
}
