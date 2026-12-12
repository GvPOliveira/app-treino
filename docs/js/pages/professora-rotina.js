// Página: rotina de um aluno (professora/rotina.html?id=ROTINA_ID)
// Dados: GET /professor/rotinas/{id}
// Cada treino abre o editor (montar-treino.html?id=TREINO); "Adicionar treino" abre o editor vazio.

import { api } from "../api.js";
import { exigirPerfil } from "../sessao.js";
import {
  $, fromTemplate, fill, quando, contar, paramNumero, showError, OBJETIVOS, DIFICULDADES, DIAS_DA_SEMANA,
} from "../ui.js";
import { proximaLetra, textoDaDivisao } from "./professora-comum.js";

const rotinaId = paramNumero("id");
const conteudo = $("#conteudo");

function tag(texto) {
  const span = document.createElement("span");
  span.className = "badge badge--on-dark";
  span.textContent = texto;
  return span;
}

function renderCabecalho(r) {
  document.title = r.nome;
  $("#titulo").textContent = r.nome;
  $("#voltar").href = `aluno-ficha.html?id=${r.aluno.id}`;
  $("#voltar-texto").textContent = r.aluno.nome;
  $("#tags").replaceChildren(
    tag(OBJETIVOS[r.objetivo] ?? r.objetivo),
    tag(DIFICULDADES[r.dificuldade] ?? r.dificuldade),
    tag(textoDaDivisao(r.tipoDivisao, r.metaSemanal)),
  );
}

function renderOrientacoes(r) {
  const card = fromTemplate("tpl-orientacoes");
  const texto = r.orientacoes ?? "";
  fill(card, { orientacoes: texto || "Sem orientações. Toque em Editar pra escrever." });
  if (!texto) card.querySelector('[data-field="orientacoes"]').classList.add("muted");
  card.querySelector('[data-link="editar"]').href = `rotina-nova.html?id=${r.id}`;
  return card;
}

// "Segunda · 5 exercícios, 16 séries · feito ontem"
function metaDoTreino(t, porDia) {
  const partes = [];
  if (porDia && t.diaSemana) partes.push(DIAS_DA_SEMANA[t.diaSemana]);
  partes.push(`${contar(t.totalExercicios, "exercício", "exercícios")}, ${contar(t.totalSeries, "série", "séries")}`);
  if (t.ultimaData) partes.push(`feito ${quando(t.ultimaData)}`);
  return partes.join(" · ");
}

function renderTreinos(r) {
  const porDia = r.tipoDivisao === "DIA_DA_SEMANA";
  const card = fromTemplate("tpl-treinos");
  const letra = proximaLetra(r.treinos.map((t) => t.letra));
  fill(card, {
    titulo: porDia ? "Treinos da semana" : "Sequência de treinos",
    adicionar: `Adicionar treino ${letra}`,
  });

  const lista = card.querySelector('[data-role="lista"]');
  for (const t of r.treinos) {
    const item = fromTemplate("tpl-treino");
    fill(item, { letra: t.letra, nome: t.nome, meta: metaDoTreino(t, porDia) });
    item.querySelector("a").href = `montar-treino.html?id=${t.id}`;
    if (t.proximo) {
      item.querySelector('[data-role="proximo"]').classList.remove("is-hidden");
      item.querySelector('[data-role="seta"]').remove();
    }
    lista.append(item);
  }
  if (r.treinos.length) card.querySelector('[data-role="vazio"]').remove();
  else lista.remove();

  // Treinos só entram na rotina ativa, e no máximo até a letra Z
  if (r.ativa && letra) card.querySelector('[data-link="adicionar"]').href = `montar-treino.html?rotina=${r.id}`;
  else card.querySelector('[data-role="acoes"]').remove();
  return card;
}

async function carregar() {
  if (!rotinaId) {
    location.replace("alunos.html");
    return;
  }
  try {
    await exigirPerfil("PROFESSOR");
    const rotina = await api.get(`/professor/rotinas/${rotinaId}`);
    renderCabecalho(rotina);
    conteudo.replaceChildren();
    if (!rotina.ativa) conteudo.append(fromTemplate("tpl-antiga"));
    conteudo.append(renderOrientacoes(rotina), renderTreinos(rotina));
  } catch (e) {
    showError(conteudo, e.status === 404 ? e.message : "Não foi possível carregar a rotina.", carregar);
  }
}

carregar();
