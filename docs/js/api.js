// Camada de acesso à API. As páginas nunca chamam fetch direto:
// passam por aqui, e é aqui que se decide entre o backend real e o mock.

import { USE_MOCK, API_BASE } from "./config.js";
import { handle } from "./mock/server.js";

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

async function mock(method, path, body) {
  // Pequena espera pra simular a rede e testar os estados de carregando
  await new Promise((r) => setTimeout(r, 150));
  const res = handle(method, path, body);
  if (res.status >= 400) throw new ApiError(res.status, res.body?.mensagem || "Erro");
  return res.body;
}

async function request(method, path, body) {
  if (USE_MOCK) return mock(method, path, body);

  const res = await fetch(API_BASE + path, {
    method,
    credentials: "same-origin", // manda o cookie de sessão do Spring Security
    headers: {
      ...(body ? { "Content-Type": "application/json" } : {}),
      ...(method === "GET" ? {} : csrfHeader()),
    },
    body: body ? JSON.stringify(body) : undefined,
  });

  if (res.status === 401) {
    location.href = "/login.html";
    throw new ApiError(401, "Sessão expirada");
  }
  const data = res.status === 204 ? null : await res.json().catch(() => null);
  if (!res.ok) throw new ApiError(res.status, data?.mensagem || "Erro ao falar com o servidor");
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
  if (USE_MOCK) return mock("POST", "/login", { login, senha });

  const res = await fetch(API_BASE + "/login", {
    method: "POST",
    credentials: "same-origin",
    headers: csrfHeader(),
    body: new URLSearchParams({ login, senha }),
  });
  const data = await res.json().catch(() => null);
  if (!res.ok) throw new ApiError(res.status, data?.mensagem || "Não foi possível entrar.");
  return data;
}

// Ainda sem botão nas telas; fica pronto pra quando entrar o "Sair".
export async function sair() {
  if (USE_MOCK) return;
  await fetch(API_BASE + "/logout", { method: "POST", credentials: "same-origin", headers: csrfHeader() });
}
