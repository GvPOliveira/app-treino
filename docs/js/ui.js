// Funções de interface usadas por várias páginas.
//
// Regra de segurança: dado que vem da API entra na tela só com textContent
// (nunca innerHTML), pra que um texto digitado por alguém não vire código.

export const $ = (sel, root = document) => root.querySelector(sel);
export const $$ = (sel, root = document) => [...root.querySelectorAll(sel)];

// Clona um <template> da página e devolve o primeiro elemento dele
export function fromTemplate(id) {
  return document.getElementById(id).content.firstElementChild.cloneNode(true);
}

// Preenche os elementos marcados com data-field="nome" usando textContent
export function fill(el, data) {
  for (const [key, value] of Object.entries(data)) {
    for (const target of el.querySelectorAll(`[data-field="${key}"]`)) {
      target.textContent = value ?? "";
    }
  }
  return el;
}

// ---------- Formatação ----------

const nf = new Intl.NumberFormat("pt-BR", { maximumFractionDigits: 1 });
export const num = (n) => (n == null ? "" : nf.format(n));

// Aceita "6,5" ou "6.5"; devolve null se vazio
export function parseNum(value) {
  if (value == null || String(value).trim() === "") return null;
  const n = Number(String(value).replace(",", "."));
  return Number.isFinite(n) ? n : null;
}

const DIAS = ["domingo", "segunda", "terça", "quarta", "quinta", "sexta", "sábado"];
const DIAS_CURTOS = ["Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb"];

// "2026-12-10" -> Date no fuso local (new Date("2026-12-10") seria UTC)
export function parseDate(iso) {
  const [y, m, d] = iso.split("-").map(Number);
  return new Date(y, m - 1, d);
}

function diasAtras(iso) {
  const hoje = new Date();
  hoje.setHours(0, 0, 0, 0);
  return Math.round((hoje - parseDate(iso)) / 86400000);
}

// "hoje", "ontem", "na segunda", "há 9 dias"
export function quando(iso) {
  const n = diasAtras(iso);
  if (n === 0) return "hoje";
  if (n === 1) return "ontem";
  if (n < 7) return `na ${DIAS[parseDate(iso).getDay()]}`.replace("na sábado", "no sábado").replace("na domingo", "no domingo");
  return `há ${n} dias`;
}

export const diaCurto = (iso) => (diasAtras(iso) === 0 ? "Hoje" : DIAS_CURTOS[parseDate(iso).getDay()]);

export function hojePorExtenso() {
  const d = new Date();
  const dia = DIAS[d.getDay()];
  return dia.charAt(0).toUpperCase() + dia.slice(1);
}

export const OBJETIVOS = {
  HIPERTROFIA: "Hipertrofia",
  EMAGRECIMENTO: "Emagrecimento",
  FORCA: "Força",
  CONDICIONAMENTO: "Condicionamento físico",
  QUALIDADE_DE_VIDA: "Qualidade de vida",
};

// ---------- Componentes ----------

const ICONS = new URL("../img/icons.svg", import.meta.url).pathname;

export function icon(name, cls = "icon") {
  const svg = document.createElementNS("http://www.w3.org/2000/svg", "svg");
  svg.setAttribute("class", cls);
  svg.setAttribute("aria-hidden", "true");
  const use = document.createElementNS("http://www.w3.org/2000/svg", "use");
  use.setAttribute("href", `${ICONS}#i-${name}`);
  svg.append(use);
  return svg;
}

const STATUS_DIA = {
  TREINOU: { cls: "day--done", icon: "check", texto: "treinou" },
  FALTOU: { cls: "day--missed", icon: "close", texto: "faltou" },
  PREVISTO: { cls: "day--planned", texto: "treino previsto" },
  HOJE: { cls: "day--today", texto: "hoje, ainda não treinou" },
  SEM_TREINO: { cls: "day--rest", texto: "sem treino" },
};

// Desenha a faixa da semana (Seg a Dom) num <ol class="week">
export function renderWeek(ol, dias) {
  ol.replaceChildren(...dias.map((d) => {
    const s = STATUS_DIA[d.status];
    const li = document.createElement("li");
    li.className = `day ${s.cls}`;
    const label = diaCurto(d.data);
    li.setAttribute("aria-label", `${label}: ${s.texto}`);
    const mark = document.createElement("span");
    mark.className = "day__mark";
    if (s.icon) mark.append(icon(s.icon));
    const text = document.createElement("span");
    text.className = "day__label";
    text.textContent = label;
    li.append(mark, text);
    return li;
  }));
}

// Mensagem curta no rodapé (ex.: "Treino registrado")
export function toast(message) {
  const el = document.createElement("div");
  el.className = "toast";
  el.setAttribute("role", "status");
  el.textContent = message;
  document.body.append(el);
  setTimeout(() => el.remove(), 4000);
}

// Estados de carregando e erro de uma área da página
export function showLoading(el) {
  el.replaceChildren();
  const p = document.createElement("p");
  p.className = "state-msg";
  p.textContent = "Carregando…";
  el.append(p);
}

export function showError(el, message, retry) {
  el.replaceChildren();
  const box = document.createElement("div");
  box.className = "card state-msg";
  const p = document.createElement("p");
  p.textContent = message;
  box.append(p);
  if (retry) {
    const b = document.createElement("button");
    b.className = "btn btn--soft btn--sm";
    b.type = "button";
    b.textContent = "Tentar de novo";
    b.addEventListener("click", retry);
    box.append(b);
  }
  el.append(box);
}
