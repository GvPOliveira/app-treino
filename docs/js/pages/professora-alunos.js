// Página: alunos da professora (professora/alunos.html)
// Dados: GET /professor/alunos. A busca filtra a lista aqui mesmo, sem ir ao servidor.

import { api } from "../api.js";
import { exigirPerfil } from "../sessao.js";
import { $, $$, fromTemplate, fill, iniciais, quando, parseDate, showError } from "../ui.js";

const lista = $("#lista");
const busca = $("#busca");

// Selo do último treino: verde se treinou hoje, amarelo se está há mais de uma semana sem treinar
function seloDoUltimoTreino(data) {
  if (!data) return { texto: "Nunca treinou", tipo: "neutral" };
  const dias = Math.round((new Date().setHours(0, 0, 0, 0) - parseDate(data)) / 86400000);
  if (dias === 0) return { texto: "Treinou hoje", tipo: "ok" };
  const texto = quando(data);
  return { texto: texto.charAt(0).toUpperCase() + texto.slice(1), tipo: dias > 7 ? "warn" : "neutral" };
}

function render(alunos) {
  if (!alunos.length) {
    showError(lista, "Nenhum aluno vinculado a você ainda.");
    return;
  }
  lista.replaceChildren(...alunos.map((a) => {
    const item = fromTemplate("tpl-aluno");
    const selo = seloDoUltimoTreino(a.ultimoTreino);
    fill(item, { iniciais: iniciais(a.nome), nome: a.nome, rotina: a.rotina ?? "Sem rotina", ultimo: selo.texto });
    item.querySelector(".badge").classList.add(`badge--${selo.tipo}`);
    item.querySelector("a").href = `aluno-ficha.html?id=${a.id}`;
    item.dataset.nome = a.nome.toLocaleLowerCase("pt-BR");
    return item;
  }));
}

busca.addEventListener("input", () => {
  const termo = busca.value.trim().toLocaleLowerCase("pt-BR");
  for (const item of $$("li[data-nome]", lista)) item.hidden = !item.dataset.nome.includes(termo);
});

async function carregar() {
  try {
    await exigirPerfil("PROFESSOR");
    render(await api.get("/professor/alunos"));
  } catch {
    showError(lista, "Não foi possível carregar os alunos.", carregar);
  }
}

carregar();
