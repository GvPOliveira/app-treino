// Quem está logado e pra onde cada perfil vai.
//
// Isto organiza as telas, mas não é a segurança do app: qualquer pessoa pode
// abrir um arquivo HTML ou chamar a API direto. Quem decide o que cada um vê é
// o backend, que confere o perfil em toda rota (/api/aluno/** só pra ALUNO,
// /api/professor/** só pra PROFESSOR).

import { api, irPara, sair, PAGINA_DE_LOGIN } from "./api.js";

// Endereços relativos a este arquivo (docs/js/sessao.js), pra funcionar em qualquer página
const INICIO = {
  PROFESSOR: new URL("../professora/inicio.html", import.meta.url).href,
  ALUNO: new URL("../aluno/inicio.html", import.meta.url).href,
};

export function inicioDoPerfil(usuario) {
  return usuario.perfis.includes("PROFESSOR") ? INICIO.PROFESSOR : INICIO.ALUNO;
}

// Chamada no começo de cada tela. Devolve o usuário logado ({ id, nome, perfis }).
// Sem login, o api.js já manda pro login; com o perfil errado, vai pro início certo.
export async function exigirPerfil(perfil) {
  const usuario = await api.get("/me");
  if (!usuario.perfis.includes(perfil)) return irPara(inicioDoPerfil(usuario));
  ligarBotoesSair();
  return usuario;
}

let botoesLigados = false; // a tela pode chamar exigirPerfil de novo ao tentar carregar outra vez

function ligarBotoesSair() {
  if (botoesLigados) return;
  botoesLigados = true;
  for (const botao of document.querySelectorAll('[data-action="sair"]')) {
    botao.addEventListener("click", async () => {
      botao.disabled = true;
      await sair();
      irPara(PAGINA_DE_LOGIN);
    });
  }
}
