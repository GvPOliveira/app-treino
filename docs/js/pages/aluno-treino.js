// Página: treino do dia (aluno/treino.html?id=TREINO_ID)
// Dados: GET /aluno/treinos/{id}/execucao  ->  POST /aluno/sessoes
//
// O que o aluno digita fica salvo como rascunho no navegador enquanto ele
// treina: se a página fechar no meio do treino, nada se perde. Sem internet
// ao finalizar, o treino vai pra fila do celular (fila.js) e é enviado depois.

import { api } from "../api.js";
import * as fila from "../fila.js";
import { exigirPerfil } from "../sessao.js";
import * as aviso from "../notificacoes.js";
import { $, $$, fromTemplate, fill, icon, num, parseNum, quando, hojePorExtenso, isoLocal, showError, duracao, cargaMuitoDiferente, CARDIOS, MOMENTOS_CARDIO, detalhesDoCardio } from "../ui.js";

const params = new URLSearchParams(location.search);
const treinoId = Number(params.get("id"));

const form = $("#form-execucao");
const listaExercicios = $("#exercicios");
const erro = $("#erro");
const botaoFinalizar = $("#finalizar");

let usuario = null;       // aluno logado ({ id, nome, perfis })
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
  if (ex.porTempo) texto += ", por tempo";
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
  if (ex.porTempo) {
    // Ex.: "Na última vez (ontem), você aguentou 45 s, 50 s e 1 min."
    const tempos = juntar(u.reps.map(duracao));
    return u.carga > 0
      ? `Na última vez (${quando(u.data)}), você fez ${kg}: ${tempos}.`
      : `Na última vez (${quando(u.data)}), você aguentou ${tempos}.`;
  }
  // Ex.: "Na última vez (ontem), você fez 22 kg por halter: 12, 12 e 10 repetições."
  return `Na última vez (${quando(u.data)}), você fez ${kg}: ${juntar(u.reps.map(String))} repetições.`;
}

const faixa = (s) => (s.repsMin === s.repsMax ? `${s.repsMin}` : `${s.repsMin}–${s.repsMax}`);

// Exercício por tempo sem carga prevista (prancha): o que conta é o tempo, e a carga é zero
const soTempo = (ex, s) => ex.porTempo && s.carga == null;

// Aquecimento sem carga prevista (a professora deixou em branco e ele ainda não fez com carga):
// sugere metade da carga de trabalho, em kg inteiro. Depois do primeiro treino, o aquecimento
// acompanha a carga que ele usou, como as séries de trabalho.
function aquecimentoEstimado(ex, s) {
  if (s.tipo !== "AQUECIMENTO" || s.carga != null || ex.porTempo) return null;
  const trabalho = ex.series.find((x) => x.tipo === "TRABALHO" && x.carga != null)?.carga ?? ex.ultimaExecucao?.carga;
  const metade = trabalho ? Math.round(trabalho / 2) : 0;
  return metade > 0 ? metade : null;
}

// ---------- Exercícios e séries ----------

function renderSerie(ex, s) {
  const li = fromTemplate("tpl-serie");
  li.classList.add(s.tipo === "AQUECIMENTO" ? "set-row--warmup" : "set-row--work");
  li.dataset.serieId = s.id;

  const unidadeDaCarga = ex.cargaPorHalter ? "kg/halter" : "kg";
  const estimada = aquecimentoEstimado(ex, s);
  fill(li, {
    ordem: s.ordem,
    tipo: s.tipo === "AQUECIMENTO" ? "Aquec." : "Trab.",
    // Por tempo: "30–45 s" (e "× 10 kg", se tiver carga). Senão: "8–10 × 40 kg"
    // "~20": aquecimento sem carga prevista, com a metade da carga de trabalho como sugestão
    previsto: ex.porTempo ? `${faixa(s)} s` : `${faixa(s)} × ${estimada != null ? `~${num(estimada)}` : num(s.carga)}`,
    unidade: ex.porTempo ? (s.carga != null ? `× ${num(s.carga)} ${unidadeDaCarga}` : "") : unidadeDaCarga,
    sobraAlvo: s.sobraAlvo != null && !ex.porTempo ? `sobrando ${s.sobraAlvo}` : "",
    cargaLabel: ex.cargaPorHalter ? "Kg por halter" : "Kg",
  });

  const carga = li.querySelector('[data-input="carga"]');
  const reps = li.querySelector('[data-input="reps"]');
  const sobra = li.querySelector('[data-input="sobra"]');
  const feita = li.querySelector('[data-input="feita"]');

  // Sem carga prevista num exercício por tempo, a carga sugerida é 0: marcar a série já basta
  carga.placeholder = num(soTempo(ex, s) ? 0 : (s.carga ?? estimada));
  reps.placeholder = String(s.repsMax);
  feita.setAttribute("aria-label", `Série ${s.ordem} feita`);
  if (ex.porTempo) {
    reps.previousElementSibling.textContent = "Seg";
    reps.max = "600";
  }

  // A sobra é contada em repetições: num exercício por tempo, não tem
  if (s.sobraAlvo == null || ex.porTempo) {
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
  // Por tempo, sem carga: o progresso é aguentar mais tempo, não subir carga
  if (aumentaOTempo(ex)) {
    card.querySelector('[data-role="badge-pode-subir"]').textContent = "Pode aumentar o tempo hoje";
    card.querySelector('[data-role="badge-subir"]').textContent = "Hora de aumentar o tempo";
    card.querySelector('[data-role="callout-pode-subir"] strong').textContent = "Pode aumentar o tempo hoje";
    card.querySelector('[data-role="callout-subir"] strong').textContent = "Hora de aumentar o tempo";
  }
  // Vem do backend (só o aluno recebe): na última vez bateu o máximo da faixa em todas as séries de trabalho
  if (ex.ultimaExecucao?.podeSubirCarga) {
    card.querySelector('[data-role="badge-pode-subir"]').classList.remove("is-hidden");
    card.querySelector('[data-role="callout-pode-subir"]').classList.remove("is-hidden");
  }

  card.querySelector(".set-list").append(...ex.series.map((s) => renderSerie(ex, s)));
  return card;
}

// Por tempo e sem carga nas séries de trabalho: o próximo passo é mais tempo, não mais carga
const aumentaOTempo = (ex) => ex.porTempo && ex.series.filter((s) => s.tipo === "TRABALHO").every((s) => s.carga == null);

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
    const maisTempo = Math.max(...valores.map((v) => v.reps ?? 0));
    meta.textContent = aumentaOTempo(ex)
      ? `${e(feitas, "série feita", "séries feitas")}, até ${duracao(maisTempo)}`
      : `${e(feitas, "série feita", "séries feitas")}, até ${num(maior)} kg${ex.cargaPorHalter ? " por halter" : ""}`;
  } else if (feitas > 0) {
    meta.textContent = `${feitas} de ${ex.series.length} séries feitas`;
  } else {
    meta.textContent = descreverSeries(ex);
  }

  // Regra (a mesma do backend, SugestaoDeCarga): todas as séries de trabalho feitas, com reps no
  // máximo da faixa e com a carga prevista ou mais (se baixou o peso pra bater as reps, ainda não é hora)
  const trabalho = ex.series
    .map((s, i) => ({ s, v: valores[i] }))
    .filter(({ s }) => s.tipo === "TRABALHO");
  const subir = trabalho.length > 0 && trabalho.every(({ s, v }) =>
    v.feita && v.reps != null && v.reps >= s.repsMax && (s.carga == null || (v.carga != null && v.carga >= s.carga)));

  card.querySelector('[data-role="badge-subir"]').classList.toggle("is-hidden", !subir);
  // Se hoje já bateu o máximo de novo, fica só o aviso de hoje (um selo por vez no topo do card)
  card.querySelector('[data-role="badge-pode-subir"]').classList.toggle("is-hidden", subir || !ex.ultimaExecucao?.podeSubirCarga);
  card.querySelector('[data-role="callout-subir"]').classList.toggle("is-hidden", !subir);
  if (subir) {
    const reps = trabalho[0].s.repsMax;
    fill(card, {
      subirTexto: aumentaOTempo(ex)
        ? `Você aguentou ${duracao(reps)} ou mais, o máximo da faixa, em todas as séries de trabalho. Na próxima vez, tente aguentar mais.`
        : `Você fez ${ex.porTempo ? duracao(reps) : `${reps} repetições`} ou mais, o máximo da faixa, em todas as séries de trabalho. Na próxima vez, suba a carga.`,
    });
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
// O cardio vem montado pela professora (antes ou depois da musculação). O aluno marca
// como feito e só preenche o que mudou: campo vazio vale o que ela previu.

const CAMPOS_CARDIO = ["minutos", "velocidadeKmh", "inclinacao", "nivel", "distanciaKm"];

function renderCardio(c, i) {
  const bloco = fromTemplate("tpl-cardio");
  bloco.dataset.cardio = i;
  const nome = CARDIOS[c.tipo]?.nome ?? "Cardio";
  fill(bloco, {
    nome: `Cardio: ${nome.toLowerCase()}`,
    previsto: `${MOMENTOS_CARDIO[c.momento]}: ${detalhesDoCardio(c)}`,
    observacao: c.observacao,
  });
  if (c.observacao) bloco.querySelector('[data-role="recado"]').classList.remove("is-hidden");

  const campos = CARDIOS[c.tipo]?.campos ?? [];
  for (const campo of bloco.querySelectorAll("[data-so]")) {
    // Mostra o campo se é desse aparelho ou se a professora preencheu mesmo assim
    const usado = campos.includes(campo.dataset.so) || c[campo.dataset.so] != null;
    campo.classList.toggle("is-hidden", !usado);
  }
  const r = Array.isArray(rascunho.cardios) ? rascunho.cardios[i] : null;
  for (const input of bloco.querySelectorAll("[data-input]")) {
    const campo = input.dataset.input;
    input.id = nextUid("cardio");
    const label = bloco.querySelector(`[data-for="${campo}"]`);
    if (label) label.htmlFor = input.id;
    if (campo === "feito") {
      input.checked = !!r?.feito;
      input.setAttribute("aria-label", `${nome} feito`);
    } else {
      input.placeholder = c[campo] == null ? "" : num(c[campo]);
      if (r?.[campo] != null) input.value = r[campo];
    }
  }
  return bloco;
}

function lerCardios() {
  return $$("[data-cardio]").map((bloco) => {
    const valores = { feito: bloco.querySelector('[data-input="feito"]').checked };
    for (const campo of CAMPOS_CARDIO) valores[campo] = bloco.querySelector(`[data-input="${campo}"]`).value;
    return valores;
  });
}

function guardarCardios() {
  rascunho.cardios = lerCardios();
  salvarRascunho();
}

// O que vai pro backend: só os cardios marcados, com o previsto onde o campo ficou vazio
function cardiosFeitos() {
  return $$("[data-cardio]").flatMap((bloco) => {
    if (!bloco.querySelector('[data-input="feito"]').checked) return [];
    const previsto = treino.cardios[Number(bloco.dataset.cardio)];
    const feito = { tipo: previsto.tipo };
    for (const campo of CAMPOS_CARDIO) {
      const texto = bloco.querySelector(`[data-input="${campo}"]`).value.trim();
      const valor = texto === "" ? previsto[campo] ?? null : parseNum(texto);
      feito[campo] = valor != null && (campo === "minutos" || campo === "nivel") ? Math.trunc(valor) : valor;
    }
    return [feito];
  });
}

// ---------- Descanso ----------
// Ao marcar uma série, começa o descanso do exercício: o contador aparece em cima da
// próxima série (ou do próximo exercício) e, com o aviso ligado, o backend manda uma
// notificação quando acabar.
//
// O contador não diminui 1 por segundo: guarda o horário em que o descanso começou e
// calcula o que falta pelo relógio. Com a tela bloqueada o navegador congela o
// JavaScript; ao voltar, a conta continua certa.

let tickDescanso = null;
let vibrou = false;

const mmss = (s) => `${Math.floor(s / 60)}:${String(s % 60).padStart(2, "0")}`;

function comecarDescanso(li) {
  const card = li.closest("details");
  const indice = $$("#exercicios > details").indexOf(card);
  const ex = treino.exercicios[indice];
  if (!ex.descansoSegundos) return pararDescanso();

  // Próxima série ainda não feita deste exercício; se não tiver, o próximo exercício que falta
  const proximaSerie = $$(".set-row", card).find((l) => l !== li && !l.querySelector('[data-input="feita"]').checked);
  let alvo;
  let texto;
  if (proximaSerie) {
    const s = ex.series.find((x) => String(x.id) === proximaSerie.dataset.serieId);
    alvo = { serieId: proximaSerie.dataset.serieId };
    texto = `série ${s.ordem} de ${ex.nome}`;
  } else {
    const proximoCard = $$("#exercicios > details").find((d, i) => i > indice && !d.classList.contains("exercise--done"));
    if (!proximoCard) return pararDescanso(); // era a última série do treino
    const proximo = treino.exercicios[$$("#exercicios > details").indexOf(proximoCard)];
    alvo = { exercicioId: proximoCard.dataset.exercicioId };
    texto = `primeira série de ${proximo.nome}`;
  }

  rascunho.descanso = { inicio: Date.now(), segundos: ex.descansoSegundos, origem: li.dataset.serieId, ...alvo };
  salvarRascunho();
  aviso.avisarDescanso(ex.descansoSegundos, texto, treinoId);
  mostrarDescanso();
}

function pararDescanso({ avisarServidor = true } = {}) {
  if (rascunho?.descanso && avisarServidor) aviso.cancelarAviso();
  if (rascunho) {
    rascunho.descanso = null;
    salvarRascunho();
  }
  clearInterval(tickDescanso);
  tickDescanso = null;
  $(".rest-timer")?.remove();
}

function mostrarDescanso() {
  const d = rascunho.descanso;
  $(".rest-timer")?.remove();
  clearInterval(tickDescanso);
  if (!d) return;

  const timer = fromTemplate("tpl-descanso");
  if (d.serieId) {
    const li = $(`.set-row[data-serie-id="${d.serieId}"]`);
    if (!li) return pararDescanso();
    li.prepend(timer);
  } else {
    const card = $(`#exercicios > details[data-exercicio-id="${d.exercicioId}"]`);
    if (!card) return pararDescanso();
    card.querySelector("summary").after(timer);
  }
  vibrou = Date.now() - d.inicio >= d.segundos * 1000; // já tinha acabado (ex.: recarregou a página)
  atualizarDescanso();
  tickDescanso = setInterval(atualizarDescanso, 1000);
}

function atualizarDescanso() {
  const d = rascunho.descanso;
  const timer = $(".rest-timer");
  if (!d || !timer) return;
  const passou = Math.floor((Date.now() - d.inicio) / 1000);
  const falta = d.segundos - passou;
  if (falta > 0) {
    fill(timer, { rotulo: "Descanso", tempo: mmss(falta) });
    return;
  }
  // Acabou: fica verde e mostra quanto passou do tempo
  timer.classList.add("rest-timer--fim");
  fill(timer, { rotulo: "Descanso acabou", tempo: `+${mmss(-falta)}` });
  if (!vibrou) {
    vibrou = true;
    navigator.vibrate?.([200, 100, 200]); // Android; o iPhone não deixa site vibrar
  }
  if (-falta > 15 * 60) pararDescanso({ avisarServidor: false }); // esqueceu aberto: some depois de 15 min
}

// Card pra ligar o aviso por notificação
function montarAviso() {
  const card = $("#card-aviso");
  const texto = $("#aviso-texto");
  const botao = $("#ligar-aviso");
  const estado = aviso.situacao();
  if (estado === "ligado") {
    aviso.conferir();
    return card.classList.add("is-hidden");
  }
  if (estado === "indisponivel") {
    if (aviso.iPhoneInstalado()) {
      texto.textContent = "Este iPhone não deixou o AryFit mandar notificações. Elas precisam do iOS 16.4 ou mais novo (veja em Ajustes, Geral, Sobre). Se o seu já é, remova o ícone do AryFit e adicione de novo pelo Safari.";
      botao.classList.add("is-hidden");
      return card.classList.remove("is-hidden");
    }
    if (!aviso.iPhoneSemInstalar()) return card.classList.add("is-hidden");
    texto.textContent = "Pra receber o aviso com a tela bloqueada, instale o app: no Safari, toque em Compartilhar e em \"Adicionar à Tela de Início\". Depois abra o AryFit pelo ícone.";
    botao.classList.add("is-hidden");
  } else if (estado === "bloqueado") {
    texto.textContent = "As notificações estão bloqueadas. Pra ligar, vá nos Ajustes do celular, em Notificações, e permita o AryFit.";
    botao.classList.add("is-hidden");
  }
  card.classList.remove("is-hidden");
}

$("#ligar-aviso").addEventListener("click", async (ev) => {
  const botao = ev.currentTarget;
  botao.disabled = true;
  try {
    const estado = await aviso.ligar();
    if (estado === "ligado") {
      $("#aviso-texto").textContent = "Aviso ligado. Quando o descanso acabar, chega uma notificação.";
      botao.classList.add("is-hidden");
      // Se já tem um descanso rodando, agenda o aviso dele também
      const d = rascunho.descanso;
      const falta = d ? Math.ceil(d.segundos - (Date.now() - d.inicio) / 1000) : 0;
      if (falta > 0) aviso.avisarDescanso(falta, "próxima série", treinoId);
    } else {
      montarAviso();
    }
  } catch {
    $("#aviso-texto").textContent = "Não foi possível ligar o aviso agora. Tente de novo mais tarde.";
  } finally {
    botao.disabled = false;
  }
});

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
  } else if (ev.target.closest("[data-cardio]")) {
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
  if (ev.target.dataset.input !== "feita") return;
  const li = ev.target.closest(".set-row");
  if (!ev.target.checked) {
    if (rascunho.descanso?.origem === li.dataset.serieId) pararDescanso();
    return;
  }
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
  comecarDescanso(li);
});

// Marcar o cardio como feito também guarda no rascunho
// Marcou sem digitar: assume o previsto e já mostra nos campos (como nas séries)
form.addEventListener("change", (ev) => {
  const bloco = ev.target.closest("[data-cardio]");
  if (!bloco) return;
  if (ev.target.dataset.input === "feito" && ev.target.checked) {
    for (const input of bloco.querySelectorAll('[data-input]:not([data-input="feito"])')) {
      if (input.value === "" && !input.closest(".is-hidden")) input.value = input.placeholder;
    }
  }
  guardarCardios();
});

// "Pular" no contador: encerra o descanso e cancela a notificação
form.addEventListener("click", (ev) => {
  if (!ev.target.closest('[data-acao="pular-descanso"]')) return;
  pararDescanso();
});

// ---------- Conferência do que ficou sem marcar ----------
// O botão Finalizar fica sempre na tela: dá pra tocar sem querer no meio do treino. Antes de
// enviar, a tela lista o que falta marcar. Se passar mesmo assim, o aluno completa pelo histórico.

function oQueFaltaMarcar() {
  const faltando = [];
  for (const ex of treino.exercicios) {
    const card = $(`#exercicios > details[data-exercicio-id="${ex.id}"]`);
    const n = card ? $$(".set-row", card).filter((li) => !valoresDaSerie(li).feita).length : 0;
    if (n) faltando.push(`• ${ex.nome}: ${n} ${n === 1 ? "série" : "séries"}`);
  }
  for (const bloco of $$("[data-cardio]")) {
    if (bloco.querySelector('[data-input="feito"]').checked) continue;
    const cardio = treino.cardios[Number(bloco.dataset.cardio)];
    faltando.push(`• Cardio: ${(CARDIOS[cardio.tipo]?.nome ?? "cardio").toLowerCase()}`);
  }
  return faltando;
}

// ---------- Conferência da carga antes de finalizar ----------
// A carga feita vira a carga prevista do próximo treino, então um erro de digitação mudaria o
// treino (ver cargaMuitoDiferente em ui.js). Antes de enviar, a tela pede pra conferir.

function cargasPraConferir(series) {
  const previstas = new Map(treino.exercicios.flatMap((ex) => ex.series.map((s) => [s.id, { ex, s }])));
  const avisos = new Map(); // um aviso por exercício
  for (const feita of series) {
    const achada = previstas.get(feita.seriePrevistaId);
    if (!achada || avisos.has(achada.ex.id)) continue;
    const { ex, s } = achada;
    // Sem carga prevista (ex.: peso do corpo), compara com a última vez. A última vez é a das séries
    // de trabalho: um aquecimento sem carga prevista não tem com o que comparar.
    const base = s.carga ?? (s.tipo === "TRABALHO" ? ex.ultimaExecucao?.carga : null);
    if (cargaMuitoDiferente(feita.carga, base)) {
      const halter = ex.cargaPorHalter ? " por halter" : "";
      const comparado = s.carga != null ? "previsto" : "última vez";
      avisos.set(ex.id, `• ${ex.nome}: ${num(feita.carga)} kg${halter} (${comparado}: ${num(base)} kg)`);
    }
  }
  return [...avisos.values()];
}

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

  const cardios = cardiosFeitos();
  if (cardios.some((c) => !c.minutos)) {
    return mostrarErro("No cardio, confira o tempo que você digitou.");
  }
  if (!series.length && !cardios.length) {
    return mostrarErro("Marque pelo menos uma série ou um cardio como feito antes de finalizar.");
  }

  const faltando = oQueFaltaMarcar();
  if (faltando.length && !confirm(`Ainda falta marcar:\n\n${faltando.join("\n")}\n\nFinalizar o treino mesmo assim?`)) {
    return;
  }

  const conferir = cargasPraConferir(series);
  if (conferir.length && !confirm(`Confira a carga antes de finalizar:\n\n${conferir.join("\n")}\n\n`
      + "A carga que você fizer vira a carga prevista do próximo treino. Está certo?")) {
    return mostrarErro("Corrija a carga e toque em Finalizar treino de novo.");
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
    // Dia em que foi feito (se for enviado depois, sem internet) e um id único pra não gravar duas vezes.
    // O id fica no rascunho: tentar finalizar de novo manda o mesmo id.
    data: isoLocal(new Date()),
    idCliente: (rascunho.idCliente ??= novoId()),
  };
  salvarRascunho();

  botaoFinalizar.disabled = true;
  botaoFinalizar.textContent = "Salvando…";
  try {
    await api.post("/aluno/sessoes", body);
    pararDescanso();
    apagarRascunho();
    location.href = "inicio.html?finalizado=1";
  } catch (err) {
    if (fila.valeTentarDeNovo(err)) {
      // Sem internet (ou servidor fora do ar): guarda no celular e segue. O início envia quando der.
      fila.guardar(usuario.id, body);
      pararDescanso();
      apagarRascunho();
      location.href = "inicio.html?finalizado=guardado";
      return;
    }
    mostrarErro(err.message || "Não foi possível salvar. Seu preenchimento continua guardado; tente de novo.");
    botaoFinalizar.disabled = false;
    botaoFinalizar.textContent = "Finalizar treino";
  }
});

// UUID v4. randomUUID só existe em HTTPS (e localhost); o resto é reserva pra navegadores antigos.
function novoId() {
  if (crypto.randomUUID) return crypto.randomUUID();
  const b = crypto.getRandomValues(new Uint8Array(16));
  b[6] = (b[6] & 0x0f) | 0x40;
  b[8] = (b[8] & 0x3f) | 0x80;
  const h = [...b].map((x) => x.toString(16).padStart(2, "0")).join("");
  return `${h.slice(0, 8)}-${h.slice(8, 12)}-${h.slice(12, 16)}-${h.slice(16, 20)}-${h.slice(20)}`;
}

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
    usuario = await exigirPerfil("ALUNO");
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

  const cardios = treino.cardios ?? [];
  const blocos = cardios.map(renderCardio);
  $("#cardios-antes").replaceChildren(...blocos.filter((_, i) => cardios[i].momento === "ANTES"));
  $("#cardios-depois").replaceChildren(...blocos.filter((_, i) => cardios[i].momento !== "ANTES"));
  $("#como-foi").value = rascunho.observacao;
  $("#dor").value = rascunho.dor;
  for (const c of $$('input[name="localDor"]')) c.checked = rascunho.locais.includes(c.value);
  $("#local-outro").value = rascunho.outroLocal;
  atualizarDor();
  mostrarDescanso();
  montarAviso();
}

carregar();
