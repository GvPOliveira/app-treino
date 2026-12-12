// Configuração do front.
//
// USE_MOCK = true: os dados vêm de js/mock/server.js (dados de exemplo salvos
// no navegador). É o modo usado no GitHub Pages, onde ainda não existe backend.
// USE_MOCK = false: as chamadas vão pro backend Spring Boot em API_BASE.
//
// Pra testar o mock em outro endereço (ex.: Live Server do VS Code), abra
// qualquer página com ?mock=1 uma vez; pra desligar, use ?mock=0.

function readMockFlag() {
  const param = new URLSearchParams(location.search).get("mock");
  try {
    if (param === "1") localStorage.setItem("app-treino:mock", "1");
    if (param === "0") localStorage.removeItem("app-treino:mock");
    return localStorage.getItem("app-treino:mock") === "1";
  } catch {
    return param === "1";
  }
}

export const USE_MOCK = location.hostname.endsWith("github.io") || readMockFlag();

// Mesmo endereço do front: o Spring Boot vai servir as páginas e a API juntos,
// então não precisa de CORS.
export const API_BASE = "/api";
