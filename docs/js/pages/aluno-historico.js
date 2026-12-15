// Página: histórico do aluno (aluno/historico.html)
// Dados: GET /aluno/sessoes?pagina=N (20 por página, do mais novo pro mais antigo)

import { api } from "../api.js";
import { exigirPerfil } from "../sessao.js";
import { $, fromTemplate, fill, contar, quando, dataCurta, toast, showError } from "../ui.js";

const conteudo = $("#conteudo");
let lista = null;   // <ul> dos treinos
let mais = null;    // bloco do botão "Ver mais"
let pagina = 0;

// "4 exercícios, 9 séries · 15 min de cardio · dor 2/10"
function resumo(s) {
  const partes = [];
  if (s.series) partes.push(`${contar(s.exercicios, "exercício", "exercícios")}, ${contar(s.series, "série", "séries")}`);
  if (s.minutosDeCardio) partes.push(`${s.minutosDeCardio} min de cardio`);
  if (s.dor) partes.push(`dor ${s.dor}/10`);
  return partes.join(" · ");
}

// "Qui, 10/12 (há 5 dias)", "Qua, 09/12 (ontem)"
const textoDaData = (iso) => `${dataCurta(iso)} (${quando(iso)})`;

function renderItem(s) {
  const li = fromTemplate("tpl-item");
  fill(li, { letra: s.letra, treino: s.treino, quando: textoDaData(s.data), resumo: resumo(s) });
  li.querySelector("a").href = `sessao.html?id=${s.id}`;
  return li;
}

async function carregarPagina() {
  const dados = await api.get(`/aluno/sessoes?pagina=${pagina}`);
  lista.append(...dados.sessoes.map(renderItem));
  mais.classList.toggle("is-hidden", !dados.temMais);
  return dados;
}

async function carregar() {
  try {
    await exigirPerfil("ALUNO");
    const card = fromTemplate("tpl-lista");
    lista = card.querySelector(".list");
    mais = card.querySelector('[data-role="mais"]');
    pagina = 0;
    const dados = await carregarPagina();
    if (!dados.sessoes.length) {
      showError(conteudo, "Você ainda não registrou nenhum treino. Os treinos que você finalizar aparecem aqui.");
      return;
    }
    mais.querySelector("button").addEventListener("click", verMais);
    conteudo.replaceChildren(card);
  } catch {
    showError(conteudo, "Não foi possível carregar seus treinos. Confira a internet e tente de novo.", carregar);
  }
}

async function verMais(ev) {
  const botao = ev.currentTarget;
  botao.disabled = true;
  botao.textContent = "Carregando…";
  pagina++;
  try {
    await carregarPagina();
  } catch {
    pagina--;
    toast("Não foi possível carregar mais treinos. Tente de novo.");
  } finally {
    botao.disabled = false;
    botao.textContent = "Ver mais";
  }
}

// Volta da tela do treino depois de excluir
if (new URLSearchParams(location.search).get("excluido") === "1") {
  toast("Treino excluído.");
  history.replaceState(null, "", location.pathname);
}

carregar();
