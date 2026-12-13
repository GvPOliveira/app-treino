// Página: treino do dia (aluno/treino.html?id=TREINO_ID)
// Dados: GET /aluno/treinos/{id}/execucao  ->  POST /aluno/sessoes
//
// O que o aluno digita fica salvo como rascunho no navegador enquanto ele
// treina: se a página fechar no meio do treino, nada se perde.

import { api } from "../api.js";
import { exigirPerfil } from "../sessao.js";
import { $, $$, fromTemplate, fill, icon, num, parseNum, quando, hojePorExtenso, showError, duracao } from "../ui.js";

const params = new URLSearchParams(location.search);
const treinoId = Number(params.get("id"));

const form = $("#form-execucao");
const listaExercicios = $("#exercicios");
const listaCardios = $("#cardios");
const erro = $("#erro");
const botaoFinalizar = $("#finalizar");

let treino = null;        // treino vindo da API
let rascunho = null;      // o que o aluno já preencheu
let uid = 0;              // ids únicos pros labels
const nextUid = (p) => `${p}-${++uid}`;

// ---------- Rascunho (localStorage) ----------

const hoje = new Date().toDateString();
const chaveRascunho = () => `app-treino:rascunho:${treinoId}`;

function lerRascunho() {
  try {
    const r = JSON.parse(localStorage.getItem(chaveRascunho()));
    if (r && r.dia === hoje) return r;
  } catch { /* sem localStorage ou rascunho inválido */ }
  return { dia: hoje, series: {}, cardios: [], observacao: "", dor: 0, locais: [], outroLocal: "" };
}

function salvarRascunho() {
  try { localStorage.setItem(chaveRascunho(), JSON.stringify(rascunho)); } catch { /* ignora */ }
}

function apagarRascunho() {
  try { localStorage.removeItem(chaveRascunho()); } catch { /* ignora */ }
}

// ---------- Textos ----------

function e(n, singular, plural) {
  return `${n} ${n === 1 ? singular : plural}`;
}

function descreverSeries(ex) {
  const aq = ex.series.filter((s) => s.tipo === "AQUECIMENTO").length;
  const tr = ex.series.length - aq;
  let texto = aq
    ? `${e(aq, "de aquecimento", "de aquecimento")} e ${tr} de trabalho`
    : `${e(tr, "série", "séries")} de trabalho`;
  if (ex.cargaPorHalter) texto += ", carga por halter";
  return texto;
}

function juntar(lista) {
  if (lista.length <= 1) return lista.join("");
  return `${lista.slice(0, -1).join(", ")} e ${lista.at(-1)}`;
}

function textoUltimaVez(ex) {
  const u = ex.ultimaExecucao;
  if (!u) return "";
  const kg = `${num(u.carga)} kg${ex.cargaPorHalter ? " por halter" : ""}`;
  // Ex.: "Na última vez (ontem), você fez 22 kg por halter: 12, 12 e 10 repetições."
  return `Na última vez (${quando(u.data)}), você fez ${kg}: ${juntar(u.reps.map(String))} repetições.`;
}

const faixa = (s) => (s.repsMin === s.repsMax ? `${s.repsMin}` : `${s.repsMin}–${s.repsMax}`);

// ---------- Exercícios e séries ----------

function renderSerie(ex, s) {
  const li = fromTemplate("tpl-serie");
  li.classList.add(s.tipo === "AQUECIMENTO" ? "set-row--warmup" : "set-row--work");
  li.dataset.serieId = s.id;

  fill(li, {
    ordem: s.ordem,
    tipo: s.tipo === "AQUECIMENTO" ? "Aquec." : "Trab.",
    previsto: `${faixa(s)} × ${num(s.carga)}`,
    unidade: ex.cargaPorHalter ? "kg/halter" : "kg",
    sobraAlvo: s.sobraAlvo != null ? `sobrando ${s.sobraAlvo}` : "",
    cargaLabel: ex.cargaPorHalter ? "Kg por halter" : "Kg",
  });

  const carga = li.querySelector('[data-input="carga"]');
  const reps = li.querySelector('[data-input="reps"]');
  const sobra = li.querySelector('[data-input="sobra"]');
  const feita = li.querySelector('[data-input="feita"]');

  carga.placeholder = num(s.carga);
  reps.placeholder = String(s.repsMax);
  feita.setAttribute("aria-label", `Série ${s.ordem} feita`);

  if (s.sobraAlvo == null) {
    li.querySelector('[data-role="sobra"]').remove();
    li.querySelector(".set-row__inputs").classList.add("set-row__inputs--two");
  } else {
    sobra.placeholder = String(s.sobraAlvo);
  }

  // Liga cada label ao seu campo
  for (const input of li.querySelectorAll(".mini-field input")) {
    input.id = nextUid("serie");
    input.previousElementSibling.htmlFor = input.id;
  }

  // Valores do rascunho
  const r = rascunho.series[s.id];
  if (r) {
    carga.value = r.carga ?? "";
    reps.value = r.reps ?? "";
    if (li.contains(sobra)) sobra.value = r.sobra ?? "";
    feita.checked = !!r.feita;
  }

  return li;
}

function renderExercicio(ex) {
  const card = fromTemplate("tpl-exercicio");
  card.dataset.exercicioId = ex.id;

  fill(card, {
    ordem: ex.ordem,
    nome: ex.nome,
    meta: descreverSeries(ex),
    observacao: ex.observacao,
    descanso: `Descanso de ${duracao(ex.descansoSegundos)} entre as séries`,
    ultimaVez: textoUltimaVez(ex),
  });
  if (ex.observacao) card.querySelector('[data-role="recado"]').classList.remove("is-hidden");
  if (ex.ultimaExecucao) card.querySelector('[data-role="ultima"]').classList.remove("is-hidden");
  // Vem do backend (só o aluno recebe): na última vez bateu o máximo da faixa em todas as séries de trabalho
  if (ex.ultimaExecucao?.podeSubirCarga) {
    card.querySelector('[data-role="badge-pode-subir"]').classList.remove("is-hidden");
    card.querySelector('[data-role="callout-pode-subir"]').classList.remove("is-hidden");
  }

  card.querySelector(".set-list").append(...ex.series.map((s) => renderSerie(ex, s)));
  return card;
}

// Lê o que está digitado numa série (ou o sugerido, se estiver vazio)
function valoresDaSerie(li) {
  const v = (name) => li.querySelector(`[data-input="${name}"]`);
  return {
    carga: parseNum(v("carga").value),
    reps: parseNum(v("reps").value),
    sobra: v("sobra") ? parseNum(v("sobra").value) : null,
    feita: v("feita").checked,
  };
}

// Recalcula o estado de um exercício: concluído? hora de subir a carga?
function atualizarExercicio(card, ex) {
  const linhas = $$(".set-row", card);
  const valores = linhas.map(valoresDaSerie);
  const concluido = valores.every((v) => v.feita);

  card.classList.toggle("exercise--done", concluido);
  const numero = card.querySelector(".exercise__number");
  if (concluido) {
    numero.replaceChildren(icon("check"));
    numero.setAttribute("aria-label", "Concluído");
  } else {
    numero.textContent = ex.ordem;
    numero.removeAttribute("aria-label");
  }

  const feitas = valores.filter((v) => v.feita).length;
  const meta = card.querySelector(".exercise__meta");
  if (concluido) {
    const maior = Math.max(...valores.map((v) => v.carga ?? 0));
    meta.textContent = `${e(feitas, "série feita", "séries feitas")}, até ${num(maior)} kg${ex.cargaPorHalter ? " por halter" : ""}`;
  } else if (feitas > 0) {
    meta.textContent = `${feitas} de ${ex.series.length} séries feitas`;
  } else {
    meta.textContent = descreverSeries(ex);
  }

  // Regra: todas as séries de trabalho feitas e com reps no máximo da faixa
  const trabalho = ex.series
    .map((s, i) => ({ s, v: valores[i] }))
    .filter(({ s }) => s.tipo === "TRABALHO");
  const subir = trabalho.length > 0 &&
    trabalho.every(({ s, v }) => v.feita && v.reps != null && v.reps >= s.repsMax);

  card.querySelector('[data-role="badge-subir"]').classList.toggle("is-hidden", !subir);
  // Se hoje já bateu o máximo de novo, fica só o aviso de hoje (um selo por vez no topo do card)
  card.querySelector('[data-role="badge-pode-subir"]').classList.toggle("is-hidden", subir || !ex.ultimaExecucao?.podeSubirCarga);
  card.querySelector('[data-role="callout-subir"]').classList.toggle("is-hidden", !subir);
  if (subir) {
    const reps = trabalho[0].s.repsMax;
    fill(card, { subirTexto: `Você fez ${reps} repetições ou mais, o máximo da faixa, em todas as séries de trabalho. Na próxima vez, suba a carga.` });
  }
  return concluido;
}

function atualizarProgresso() {
  const cards = $$("#exercicios > details");
  const concluidos = cards.map((card, i) => atualizarExercicio(card, treino.exercicios[i]));
  const feitos = concluidos.filter(Boolean).length;

  $("#barra").replaceChildren(...concluidos.map((ok) => {
    const p = document.createElement("span");
    p.className = ok ? "plate plate--done" : "plate";
    return p;
  }));
  $("#barra").setAttribute("aria-label", `${feitos} de ${cards.length} exercícios feitos`);
  $("#progresso-num").textContent = `${feitos} de ${cards.length}`;
}

// ---------- Cardio ----------

function adicionarCardio(dados = {}) {
  const bloco = fromTemplate("tpl-cardio");
  for (const label of bloco.querySelectorAll("[data-for]")) {
    const input = label.closest(".field").querySelector("[data-input]");
    input.id = nextUid("cardio");
    label.htmlFor = input.id;
  }
  for (const [k, v] of Object.entries(dados)) {
    const input = bloco.querySelector(`[data-input="${k}"]`);
    if (input && v != null) input.value = typeof v === "number" ? num(v) : v;
  }
  bloco.querySelector('[data-role="remover"]').addEventListener("click", () => {
    bloco.remove();
    guardarCardios();
  });
  listaCardios.append(bloco);
  $("#add-cardio span").textContent = "Adicionar outro cardio";
}

function lerCardios() {
  return $$(".cardio", listaCardios).map((b) => {
    const v = (name) => b.querySelector(`[data-input="${name}"]`).value;
    return {
      tipo: v("tipo"),
      minutos: parseNum(v("minutos")),
      velocidadeKmh: parseNum(v("velocidadeKmh")),
      distanciaKm: parseNum(v("distanciaKm")),
    };
  });
}

function guardarCardios() {
  rascunho.cardios = lerCardios();
  salvarRascunho();
}

// ---------- Dor ----------

function atualizarDor() {
  const dor = $("#dor");
  $("#dor-valor").textContent = `${dor.value}/10`;
  $("#locais-dor").classList.toggle("is-hidden", dor.value === "0");
}

// ---------- Eventos ----------

form.addEventListener("input", (ev) => {
  const li = ev.target.closest(".set-row");
  if (li) {
    rascunho.series[li.dataset.serieId] = valoresDaSerie(li);
    atualizarProgresso();
  } else if (ev.target.closest(".cardio")) {
    guardarCardios();
  } else {
    rascunho.observacao = $("#como-foi").value;
    rascunho.dor = Number($("#dor").value);
    rascunho.locais = $$('input[name="localDor"]:checked').map((c) => c.value);
    rascunho.outroLocal = $("#local-outro").value;
    atualizarDor();
  }
  salvarRascunho();
  erro.classList.add("is-hidden");
});

// Marcou a série sem digitar: assume o sugerido e já mostra nos campos
form.addEventListener("change", (ev) => {
  if (ev.target.dataset.input !== "feita" || !ev.target.checked) return;
  const li = ev.target.closest(".set-row");
  for (const name of ["carga", "reps", "sobra"]) {
    const input = li.querySelector(`[data-input="${name}"]`);
    if (input && input.value === "") input.value = input.placeholder;
  }
  rascunho.series[li.dataset.serieId] = valoresDaSerie(li);
  salvarRascunho();
  atualizarProgresso();

  // Terminou o exercício: abre o próximo que falta
  const card = li.closest("details");
  if (card.classList.contains("exercise--done")) {
    const proximo = $$("#exercicios > details").find((d) => !d.classList.contains("exercise--done"));
    if (proximo && proximo !== card) {
      card.open = false;
      proximo.open = true;
      proximo.scrollIntoView({ behavior: "smooth", block: "start" });
    }
  }
});

$("#add-cardio").addEventListener("click", () => adicionarCardio());

form.addEventListener("submit", async (ev) => {
  ev.preventDefault();

  const series = [];
  for (const li of $$(".set-row")) {
    const v = valoresDaSerie(li);
    if (!v.feita) continue;
    if (v.carga == null || v.reps == null) {
      return mostrarErro("Preencha a carga e as repetições das séries marcadas como feitas.");
    }
    series.push({ seriePrevistaId: Number(li.dataset.serieId), carga: v.carga, reps: v.reps, sobra: v.sobra });
  }

  const cardios = lerCardios().filter((c) => c.minutos != null || c.velocidadeKmh != null || c.distanciaKm != null);
  if (cardios.some((c) => c.minutos == null || (c.velocidadeKmh == null && c.distanciaKm == null))) {
    return mostrarErro("No cardio, preencha o tempo e a velocidade ou a distância.");
  }
  if (!series.length && !cardios.length) {
    return mostrarErro("Marque pelo menos uma série como feita antes de finalizar.");
  }

  const dor = Number($("#dor").value);
  const body = {
    treinoId,
    series,
    cardios,
    observacao: $("#como-foi").value.trim(),
    dor: {
      nivel: dor,
      locais: dor > 0 ? $$('input[name="localDor"]:checked').map((c) => c.value) : [],
      outroLocal: dor > 0 ? $("#local-outro").value.trim() : "",
    },
  };

  botaoFinalizar.disabled = true;
  botaoFinalizar.textContent = "Salvando…";
  try {
    await api.post("/aluno/sessoes", body);
    apagarRascunho();
    location.href = "inicio.html?finalizado=1";
  } catch (err) {
    mostrarErro(err.message || "Não foi possível salvar. Seu preenchimento continua guardado; tente de novo.");
    botaoFinalizar.disabled = false;
    botaoFinalizar.textContent = "Finalizar treino";
  }
});

function mostrarErro(msg) {
  erro.textContent = msg;
  erro.classList.remove("is-hidden");
}

// ---------- Início ----------

async function carregar() {
  if (!treinoId) {
    location.href = "inicio.html";
    return;
  }
  try {
    await exigirPerfil("ALUNO");
    treino = await api.get(`/aluno/treinos/${treinoId}/execucao`);
  } catch (err) {
    $("#titulo").textContent = "Treino";
    showError(listaExercicios, err.status === 404 ? "Esse treino não existe mais." : "Não foi possível carregar o treino.", carregar);
    return;
  }

  rascunho = lerRascunho();
  document.title = treino.nome;
  $("#titulo").textContent = treino.nome;
  $("#contexto").textContent = `${hojePorExtenso()}, treino ${treino.letra}`;

  listaExercicios.replaceChildren(...treino.exercicios.map(renderExercicio));
  atualizarProgresso();
  const primeiroAberto = $$("#exercicios > details").find((d) => !d.classList.contains("exercise--done"));
  if (primeiroAberto) primeiroAberto.open = true;

  for (const c of rascunho.cardios) adicionarCardio(c);
  $("#como-foi").value = rascunho.observacao;
  $("#dor").value = rascunho.dor;
  for (const c of $$('input[name="localDor"]')) c.checked = rascunho.locais.includes(c.value);
  $("#local-outro").value = rascunho.outroLocal;
  atualizarDor();
}

carregar();
