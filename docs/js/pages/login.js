// Página: entrar (login.html)
// Dados: POST /login. Depois do login, a professora vai pro início dela e o aluno pro dele.

import { entrar } from "../api.js";
import { USE_MOCK } from "../config.js";
import { inicioDoPerfil } from "../sessao.js";
import { $ } from "../ui.js";

const form = $("#form-login");
const erro = $("#erro");
const botao = $("#entrar");

// No GitHub Pages não tem backend: o mock aceita qualquer senha, e o login decide o perfil
if (USE_MOCK) $("#aviso-mock").classList.remove("is-hidden");

form.addEventListener("submit", async (ev) => {
  ev.preventDefault();
  erro.classList.add("is-hidden");
  botao.disabled = true;
  botao.textContent = "Entrando…";

  try {
    const usuario = await entrar($("#login").value.trim(), $("#senha").value);
    location.replace(inicioDoPerfil(usuario));
  } catch (e) {
    erro.textContent = e.message;
    erro.classList.remove("is-hidden");
    botao.disabled = false;
    botao.textContent = "Entrar";
  }
});
