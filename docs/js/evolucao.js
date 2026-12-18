// Peças comuns das telas de evolução: a visão geral (pages/estatisticas.js)
// e a tela de um exercício (pages/evolucao-exercicio.js).

import { num, parseDate, paramNumero, icon, duracao } from "./ui.js";

export const PERFIL = document.body.dataset.perfil; // "ALUNO" ou "PROFESSOR"
export const alunoId = PERFIL === "PROFESSOR" ? paramNumero("aluno") : null;

// el("p", { class: "x" }, "texto", outroElemento)
export function el(tag, attrs = {}, ...filhos) {
  const e = document.createElement(tag);
  for (const [k, v] of Object.entries(attrs)) {
    if (v != null) e.setAttribute(k, v);
  }
  e.append(...filhos.flat().filter((f) => f != null));
  return e;
}

export function card(titulo, ...filhos) {
  return el("section", { class: "card" }, el("div", { class: "card__head" }, el("h2", { class: "card__title" }, titulo)), ...filhos);
}

export const diaMes = (iso) => parseDate(iso).toLocaleDateString("pt-BR", { day: "2-digit", month: "2-digit" });
// Espaço que não quebra: "20 kg" nunca fica "20" numa linha e "kg" na outra
export const kg = (n) => `${num(n)}\u00a0kg`;
// Repetições ou, num exercício por tempo, o tempo: "10" ou "1 min 30 s"
export const quantidade = (porTempo, reps) => (porTempo ? duracao(reps).replaceAll(" ", "\u00a0") : String(reps));
// "44 kg × 10" ou, sem carga, "40 reps". Por tempo: "50 s" ou "10 kg × 50 s"
export const serie = (semCarga, carga, reps, porTempo = false) => {
  if (semCarga) return porTempo ? quantidade(true, reps) : `${reps} reps`;
  return `${kg(carga)} × ${quantidade(porTempo, reps)}`;
};
export const comSinal = (n) => `${n > 0 ? "+" : n < 0 ? "−" : ""}${num(Math.abs(n))}`;

// ---------- Período ----------

const PERIODOS = ["SEMANAS_4", "MESES_3", "TUDO"];

// O período vem no endereço (?periodo=), pra voltar de um exercício no mesmo período
export function periodoDoEndereco() {
  const p = new URLSearchParams(location.search).get("periodo");
  return PERIODOS.includes(p) ? p : "MESES_3";
}

// As abas do cabeçalho: marca a atual, troca o endereço e avisa a página
export function abasDePeriodo(atual, aoTrocar) {
  const marcar = () => {
    for (const b of document.querySelectorAll("[data-periodo]")) {
      if (b.dataset.periodo === atual) b.setAttribute("aria-current", "true");
      else b.removeAttribute("aria-current");
    }
  };
  for (const b of document.querySelectorAll("[data-periodo]")) {
    b.addEventListener("click", () => {
      if (b.dataset.periodo === atual) return;
      atual = b.dataset.periodo;
      marcar();
      const url = new URL(location.href);
      url.searchParams.set("periodo", atual);
      history.replaceState(null, "", url);
      aoTrocar(atual);
    });
  }
  marcar();
}

// Endereços entre as duas telas (a professora leva o aluno junto)
export function enderecoDaEvolucao(periodo) {
  const p = new URLSearchParams({ periodo });
  if (alunoId) p.set("aluno", alunoId);
  return `estatisticas.html?${p}`;
}

export function enderecoDoExercicio(exercicioId, periodo) {
  const p = new URLSearchParams({ id: exercicioId, periodo });
  if (alunoId) p.set("aluno", alunoId);
  return `evolucao-exercicio.html?${p}`;
}

// ---------- Situação de um exercício ----------

// Como cada situação aparece: cor, ícone e nome (a cor nunca vem sozinha)
export const SITUACOES = {
  EVOLUINDO: { classe: "badge--ok", icone: "arrow-up", nome: "Evoluindo" },
  MANTENDO: { classe: "badge--neutral", icone: null, nome: "Mantendo" },
  SEM_PROGRESSO: { classe: "badge--warn", icone: "alert", nome: "Sem progresso" },
  NOVO: { classe: "badge--neutral", icone: null, nome: "1º treino" },
};

export function selo(situacao) {
  const s = SITUACOES[situacao];
  return el("span", { class: `badge badge--com-icone ${s.classe}` }, s.icone ? icon(s.icone, "icon icon--sm") : null, s.nome);
}

// O que mudou no período: "40 kg × 8 → 42,5 kg × 9"
export function mudanca(e) {
  const antes = serie(e.semCarga, e.pontos[0].carga, e.pontos[0].reps, e.porTempo);
  const agora = serie(e.semCarga, e.pontos.at(-1).carga, e.pontos.at(-1).reps, e.porTempo);
  return antes === agora ? agora : `${antes} → ${agora}`;
}

// A linha embaixo do nome: o que mudou ou, parado, há quanto tempo
export function resumoDoExercicio(e) {
  if (e.situacao === "SEM_PROGRESSO") {
    return `${serie(e.semCarga, e.recorde.carga, e.recorde.reps, e.porTempo)} há ${e.treinosSemPassar} treinos`;
  }
  return mudanca(e);
}
