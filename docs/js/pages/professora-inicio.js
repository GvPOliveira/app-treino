// Página: início da professora (professora/inicio.html)
// Dados: GET /me (conferência do perfil) e GET /professor/inicio

import { api } from "../api.js";
import { exigirPerfil } from "../sessao.js";
import { $, fromTemplate, fill, quandoComHora, iniciais, showError } from "../ui.js";
import { tagsDoTreino } from "./professora-comum.js";

const conteudo = $("#conteudo");

function saudacao() {
  const h = new Date().getHours();
  if (h < 12) return "Bom dia";
  if (h < 18) return "Boa tarde";
  return "Boa noite";
}

function renderAlunos(total) {
  const card = fromTemplate("tpl-alunos");
  fill(card, { total: total === 1 ? "1 aluno" : `${total} alunos` });
  return card;
}

function renderTreinos(treinos) {
  const card = fromTemplate("tpl-treinos");
  const lista = card.querySelector(".list");
  for (const t of treinos) {
    const item = fromTemplate("tpl-treino");
    fill(item, {
      iniciais: iniciais(t.aluno.nome),
      titulo: `${t.aluno.nome} finalizou o Treino ${t.letra}`,
      quando: quandoComHora(t.registradaEm),
      observacao: t.observacao,
    });
    if (t.observacao) item.querySelector('[data-field="observacao"]').classList.remove("is-hidden");
    item.querySelector(".tags").replaceChildren(...tagsDoTreino(t));
    item.querySelector("a").href = `aluno-ficha.html?id=${t.aluno.id}`;
    lista.append(item);
  }
  card.querySelector('[data-role="vazio"]').classList.toggle("is-hidden", treinos.length > 0);
  return card;
}

async function carregar() {
  try {
    const me = await exigirPerfil("PROFESSOR");
    $("#saudacao").textContent = saudacao();
    $("#nome").textContent = me.nome;
    $("#avatar").textContent = iniciais(me.nome);

    const dados = await api.get("/professor/inicio");
    conteudo.replaceChildren(renderAlunos(dados.totalAlunos), renderTreinos(dados.ultimosTreinos));
  } catch {
    showError(conteudo, "Não foi possível carregar o início. Confira a internet e tente de novo.", carregar);
  }
}

carregar();
