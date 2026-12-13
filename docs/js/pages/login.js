// Página: entrar (login.html)
// Dados: POST /login. Depois do login, a professora vai pro início dela e o aluno pro dele.
// Se a sessão expirou no meio do uso, o endereço traz ?voltar=/pagina-de-antes: depois
// de entrar, a pessoa volta pra lá (a página confere o perfil de novo ao abrir).

import { entrar } from "../api.js";
import { USE_MOCK } from "../config.js";
import { inicioDoPerfil } from "../sessao.js";
import { $ } from "../ui.js";

const form = $("#form-login");
const erro = $("#erro");
const botao = $("#entrar");

// No GitHub Pages não tem backend: o mock aceita qualquer senha, e o login decide o perfil
if (USE_MOCK) $("#aviso-mock").classList.remove("is-hidden");

// Só aceita voltar pra uma página deste mesmo site. Sem essa conferência, um link
// como login.html?voltar=https://site-falso.com mandaria a pessoa pra fora depois
// de entrar (o nome disso é "open redirect").
function enderecoDeVolta() {
  const voltar = new URLSearchParams(location.search).get("voltar");
  if (!voltar || !voltar.startsWith("/")) return null;
  const url = new URL(voltar, location.origin);
  return url.origin === location.origin ? url.href : null;
}

const voltar = enderecoDeVolta();
if (voltar) $("#aviso-sessao").classList.remove("is-hidden");

form.addEventListener("submit", async (ev) => {
  ev.preventDefault();
  erro.classList.add("is-hidden");
  botao.disabled = true;
  botao.textContent = "Entrando…";

  try {
    const usuario = await entrar($("#login").value.trim(), $("#senha").value);
    location.replace(voltar ?? inicioDoPerfil(usuario));
  } catch (e) {
    erro.textContent = e.message;
    erro.classList.remove("is-hidden");
    botao.disabled = false;
    botao.textContent = "Entrar";
  }
});
