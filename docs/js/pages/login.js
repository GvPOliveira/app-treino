// Página: entrar (login.html)
// Dados: POST /login. Depois do login, a professora vai pro início dela e o aluno pro dele.

import { entrar } from "../api.js";
import { $ } from "../ui.js";

const form = $("#form-login");
const erro = $("#erro");
const botao = $("#entrar");

form.addEventListener("submit", async (ev) => {
  ev.preventDefault();
  erro.classList.add("is-hidden");
  botao.disabled = true;
  botao.textContent = "Entrando…";

  try {
    const usuario = await entrar($("#login").value.trim(), $("#senha").value);
    location.href = usuario.perfis.includes("PROFESSOR") ? "professor-inicio.html" : "aluno/inicio.html";
  } catch (e) {
    erro.textContent = e.message;
    erro.classList.remove("is-hidden");
    botao.disabled = false;
    botao.textContent = "Entrar";
  }
});
