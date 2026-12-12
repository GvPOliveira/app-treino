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

async function request(method, path, body) {
  if (USE_MOCK) {
    // Pequena espera pra simular a rede e testar os estados de carregando
    await new Promise((r) => setTimeout(r, 150));
    const res = handle(method, path, body);
    if (res.status >= 400) throw new ApiError(res.status, res.body?.mensagem || "Erro");
    return res.body;
  }

  const res = await fetch(API_BASE + path, {
    method,
    credentials: "same-origin", // manda o cookie de sessão do Spring Security
    headers: body ? { "Content-Type": "application/json" } : {},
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
