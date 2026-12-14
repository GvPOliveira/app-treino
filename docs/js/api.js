// Camada de acesso à API. As páginas nunca chamam fetch direto:
// passam por aqui, e é aqui que se decide entre o backend real e o mock.

import { USE_MOCK, API_BASE } from "./config.js";
import { handle } from "./mock/server.js";
import { avisarSemInternet, avisarDadosNovos, limparDadosSalvos } from "./offline.js";

export class ApiError extends Error {
  constructor(status, message) {
    super(message);
    this.status = status;
  }
}

// Proteção contra CSRF: o backend manda um token no cookie XSRF-TOKEN e
// exige ele de volta no cabeçalho X-XSRF-TOKEN em todo POST/PUT/DELETE.
function csrfHeader() {
  const match = document.cookie.match(/(?:^|; )XSRF-TOKEN=([^;]*)/);
  return match ? { "X-XSRF-TOKEN": decodeURIComponent(match[1]) } : {};
}

// Troca de página. A promessa devolvida nunca termina: quem esperava a resposta
// fica parado, em vez de seguir e mostrar um erro na tela que já está saindo.
export function irPara(url) {
  location.replace(url);
  return new Promise(() => {});
}

// Endereço relativo a este arquivo (docs/js/api.js), não à página aberta:
// funciona no Spring Boot (/login.html) e no GitHub Pages (/app-treino/login.html).
export const PAGINA_DE_LOGIN = new URL("../login.html", import.meta.url).href;

async function mock(method, path, body) {
  // Pequena espera pra simular a rede e testar os estados de carregando
  await new Promise((r) => setTimeout(r, 150));
  const res = handle(method, path, body);
  return { status: res.status, data: res.body ?? null };
}

async function servidor(method, path, body) {
  const res = await fetch(API_BASE + path, {
    method,
    credentials: "same-origin", // manda o cookie de sessão do Spring Security
    headers: {
      ...(body ? { "Content-Type": "application/json" } : {}),
      ...(method === "GET" ? {} : csrfHeader()),
    },
    body: body ? JSON.stringify(body) : undefined,
    // Sinal fraco pode deixar o pedido pendurado: depois de 20 s desiste (e a tela trata como sem internet)
    signal: AbortSignal.timeout?.(20000),
  });
  // Sem internet, o service worker responde com a última resposta salva e marca este cabeçalho
  if (res.headers.get("X-Usado-Sem-Rede")) avisarSemInternet(res.headers.get("X-Salvo-Em"));
  else avisarDadosNovos();
  const data = res.status === 204 ? null : await res.json().catch(() => null);
  return { status: res.status, data };
}

async function request(method, path, body) {
  const { status, data } = await (USE_MOCK ? mock : servidor)(method, path, body);

  // Sem login (ou a sessão de 30 dias acabou): vai pra tela de entrar e, depois
  // do login, volta pra esta mesma página. O evento avisa a página antes de sair
  // (a de montar treino usa isso pra não perguntar "sair sem salvar?": o rascunho já está guardado).
  if (status === 401) {
    window.dispatchEvent(new Event("sessao-expirada"));
    const login = new URL(PAGINA_DE_LOGIN);
    login.searchParams.set("voltar", location.pathname + location.search);
    return irPara(login.href);
  }
  if (status >= 400) throw new ApiError(status, data?.mensagem || "Erro ao falar com o servidor");
  return data;
}

export const api = {
  get: (path) => request("GET", path),
  post: (path, body) => request("POST", path, body),
  put: (path, body) => request("PUT", path, body),
  delete: (path) => request("DELETE", path),
};

// Login fica fora do request(): aqui um 401 quer dizer "senha errada", não "sessão expirada".
// O Spring Security recebe login e senha como formulário, não como JSON.
// Devolve o usuário logado: { id, nome, perfis }.
export async function entrar(login, senha) {
  if (USE_MOCK) {
    const { status, data } = await mock("POST", "/login", { login, senha });
    if (status >= 400) throw new ApiError(status, data?.mensagem || "Não foi possível entrar.");
    return data;
  }

  const res = await fetch(API_BASE + "/login", {
    method: "POST",
    credentials: "same-origin",
    headers: csrfHeader(),
    body: new URLSearchParams({ login, senha }),
  });
  const data = await res.json().catch(() => null);
  if (!res.ok) throw new ApiError(res.status, data?.mensagem || "Não foi possível entrar.");
  await limparDadosSalvos(); // os dados guardados no celular eram de quem estava logado antes
  return data;
}

// Encerra a sessão no servidor. Se a rede falhar, segue mesmo assim: quem chama
// manda pro login, e a sessão expira sozinha depois de 30 dias sem uso.
export async function sair() {
  try {
    if (USE_MOCK) {
      await mock("POST", "/logout");
    } else {
      await fetch(API_BASE + "/logout", { method: "POST", credentials: "same-origin", headers: csrfHeader() });
    }
  } catch { /* sem rede: ignora */ }
  await limparDadosSalvos();
}
