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

// Até 2 casas: anilha de 1,25 kg (31,25 kg) e balança com 0,05 kg (80,35 kg). Com 1 casa, o número
// aparecia arredondado e, nos campos que vêm preenchidos (corrigir treino, editar medida, carga
// sugerida), era salvo arredondado.
const nf = new Intl.NumberFormat("pt-BR", { maximumFractionDigits: 2 });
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

// "2026-12-10" de um Date, no fuso local (toISOString usaria UTC)
export function isoLocal(date) {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, "0");
  const d = String(date.getDate()).padStart(2, "0");
  return `${y}-${m}-${d}`;
}

// Momento de um registro: "Hoje, 6h52", "Na segunda, 19h05" ou "12/11, 9h10"
export function quandoComHora(instante) {
  const d = new Date(instante);
  const iso = isoLocal(d);
  const dia = diasAtras(iso) < 7
    ? quando(iso)
    : `${String(d.getDate()).padStart(2, "0")}/${String(d.getMonth() + 1).padStart(2, "0")}`;
  const hora = `${d.getHours()}h${String(d.getMinutes()).padStart(2, "0")}`;
  return `${dia.charAt(0).toUpperCase()}${dia.slice(1)}, ${hora}`;
}

// "Qui, 10/12" (com o ano, "Qui, 10/12/2025", se não for deste ano)
export function dataCurta(iso) {
  const d = parseDate(iso);
  const dia = `${DIAS_CURTOS[d.getDay()]}, ${String(d.getDate()).padStart(2, "0")}/${String(d.getMonth() + 1).padStart(2, "0")}`;
  return d.getFullYear() === new Date().getFullYear() ? dia : `${dia}/${d.getFullYear()}`;
}

// A carga feita numa série de trabalho vira a carga prevista do próximo treino (pra cima ou pra
// baixo). Então um erro de digitação, como 120 no lugar de 12 (ou 4 no lugar de 40), mudaria o
// treino. As telas que registram ou corrigem carga pedem pra conferir quando ela fica muito longe
// da base: 50% acima ou abaixo, e pelo menos 5 kg de diferença (de 2 pra 4 kg num halter é normal;
// baixar 10% num dia ruim também não pergunta nada).
const FATOR = 1.5;
const DIFERENCA_MINIMA_KG = 5;

export function cargaMuitoDiferente(carga, base) {
  if (!base || Math.abs(carga - base) < DIFERENCA_MINIMA_KG) return false;
  return carga > base * FATOR || carga < base / FATOR;
}

// duracao(45) -> "45 s"; duracao(90) -> "1 min 30 s"; duracao(120) -> "2 min"
export function duracao(segundos) {
  if (segundos < 60) return `${segundos} s`;
  const min = Math.floor(segundos / 60);
  const resto = segundos % 60;
  return resto ? `${min} min ${resto} s` : `${min} min`;
}

// contar(1, "série", "séries") -> "1 série"; contar(3, ...) -> "3 séries"
export const contar = (n, um, varios) => `${n} ${n === 1 ? um : varios}`;

// "Gabriel" -> "G"; "Marina Costa" -> "MC"
export function iniciais(nome) {
  const partes = nome.trim().split(/\s+/);
  const letras = partes.length > 1 ? partes[0][0] + partes.at(-1)[0] : partes[0][0];
  return letras.toUpperCase();
}

// Lê um parâmetro numérico do endereço (?id=12); null se faltar
export function paramNumero(nome) {
  const valor = Number(new URLSearchParams(location.search).get(nome));
  return Number.isInteger(valor) && valor > 0 ? valor : null;
}

export const DIFICULDADES = {
  ADAPTACAO: "Adaptação",
  INICIANTE: "Iniciante",
  INTERMEDIARIO: "Intermediário",
  AVANCADO: "Avançado",
};

// Dias como a API manda (java.time.DayOfWeek), na ordem da semana
export const DIAS_DA_SEMANA = {
  MONDAY: "Segunda",
  TUESDAY: "Terça",
  WEDNESDAY: "Quarta",
  THURSDAY: "Quinta",
  FRIDAY: "Sexta",
  SATURDAY: "Sábado",
  SUNDAY: "Domingo",
};

export const LOCAIS_DOR = { TORNOZELO: "tornozelo", JOELHO: "joelho", OUTRO: "outro local" };

// ---------- Cardio ----------
// Nome de cada tipo e os campos que fazem sentido pra ele (além do tempo, que vale pra todos).
// Backend, telas da professora e do aluno usam a mesma lista.
export const CARDIOS = {
  ESTEIRA: { nome: "Esteira", campos: ["velocidadeKmh", "inclinacao"] },
  ESCADA: { nome: "Escada", campos: ["nivel"] },
  BICICLETA: { nome: "Bicicleta", campos: ["nivel"] },
  ELIPTICO: { nome: "Elíptico", campos: ["nivel"] },
  REMO: { nome: "Remo", campos: ["nivel"] },
  CORRIDA: { nome: "Corrida na rua", campos: ["distanciaKm"] },
  OUTRO: { nome: "Outro cardio", campos: [] },
};

export const MOMENTOS_CARDIO = { ANTES: "Antes da musculação", DEPOIS: "Depois da musculação" };

// "10 min, 6,5 km/h, inclinação 3%" (sem o nome do aparelho)
export function detalhesDoCardio(c) {
  const partes = [`${c.minutos} min`];
  if (c.velocidadeKmh != null) partes.push(`${num(c.velocidadeKmh)} km/h`);
  if (c.inclinacao != null) partes.push(`inclinação ${num(c.inclinacao)}%`);
  if (c.nivel != null) partes.push(`nível ${c.nivel}`);
  if (c.distanciaKm != null) partes.push(`${num(c.distanciaKm)} km`);
  return partes.join(", ");
}

// "esteira (10 min, 6,5 km/h, inclinação 3%)"
export function textoDoCardio(c) {
  const nome = (CARDIOS[c.tipo]?.nome ?? "Cardio").toLowerCase();
  return `${nome} (${detalhesDoCardio(c)})`;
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
