// Notificações do AryFit (Web Push): o aviso de fim do descanso.
//
// Como funciona:
//  1. o service worker (sw.js) fica registrado no navegador;
//  2. com a permissão dada, o navegador cria uma "inscrição" (endereço + chaves) no
//     serviço de notificações da Apple ou do Google, e a gente guarda no backend;
//  3. ao começar um descanso, o backend agenda e, na hora, manda a notificação pra lá.
//
// No iPhone só funciona com o app instalado na tela de início (iOS 16.4 ou mais novo).

import { api } from "./api.js";
import { USE_MOCK } from "./config.js";

const ARQUIVO_SW = new URL("../sw.js", import.meta.url);

const suportado = () =>
  !USE_MOCK && "serviceWorker" in navigator && "PushManager" in window && "Notification" in window;

// iPhone/iPad aberto no Safari (não instalado): aí não tem notificação, só instalando
export const iPhoneSemInstalar = () =>
  /iPhone|iPad|iPod/.test(navigator.userAgent) && !navigator.standalone && !USE_MOCK;

export const iPhoneInstalado = () =>
  /iPhone|iPad|iPod/.test(navigator.userAgent) && navigator.standalone === true && !USE_MOCK;

// "indisponivel" | "bloqueado" | "desligado" | "ligado"
export function situacao() {
  if (!suportado()) return "indisponivel";
  if (Notification.permission === "denied") return "bloqueado";
  return Notification.permission === "granted" ? "ligado" : "desligado";
}

async function inscrever() {
  const registro = await navigator.serviceWorker.register(ARQUIVO_SW, { type: "classic" });
  await navigator.serviceWorker.ready;
  let inscricao = await registro.pushManager.getSubscription();
  if (!inscricao) {
    const { chavePublica } = await api.get("/notificacoes/chave");
    inscricao = await registro.pushManager.subscribe({
      userVisibleOnly: true, // promessa de sempre mostrar o que chegar (exigência dos navegadores)
      applicationServerKey: deBase64Url(chavePublica),
    });
  }
  // Manda sempre: atualiza o dono se outra pessoa entrou neste aparelho
  await api.post("/notificacoes/inscricoes", inscricao.toJSON());
}

// Pede a permissão. Precisa ser chamado num toque do usuário (o iPhone exige).
export async function ligar() {
  const permissao = await Notification.requestPermission();
  if (permissao !== "granted") return situacao();
  await inscrever();
  return "ligado";
}

// Já tinha permissão: confere a inscrição em silêncio ao abrir o treino
export async function conferir() {
  if (situacao() !== "ligado") return;
  try {
    await inscrever();
  } catch { /* sem rede ou serviço fora: o contador na tela continua funcionando */ }
}

// Começou um descanso: o backend avisa daqui a "segundos"
export function avisarDescanso(segundos, proximo, treinoId) {
  if (situacao() !== "ligado") return;
  api.post("/aluno/descanso", { segundos, proximo, treinoId }).catch(() => {});
}

export function cancelarAviso() {
  if (situacao() !== "ligado") return;
  api.delete("/aluno/descanso").catch(() => {});
}

function deBase64Url(texto) {
  const base64 = (texto + "=".repeat((4 - (texto.length % 4)) % 4)).replace(/-/g, "+").replace(/_/g, "/");
  return Uint8Array.from(atob(base64), (c) => c.charCodeAt(0));
}
