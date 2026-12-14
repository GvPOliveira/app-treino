// Página: estatísticas de evolução (aluno/estatisticas.html e professora/estatisticas.html?aluno=ID)
// Dados: GET /aluno/estatisticas ou GET /professor/alunos/{id}/estatisticas, com ?periodo=
// PDF:   o mesmo caminho + /pdf (gerado no backend)
//
// A mesma tela serve aos dois perfis: o <body data-perfil="..."> diz quem é.

import { api, irPara, PAGINA_DE_LOGIN } from "../api.js";
import { USE_MOCK, API_BASE } from "../config.js";
import { exigirPerfil } from "../sessao.js";
import { $, num, parseDate, contar, paramNumero, showError, showLoading, LOCAIS_DOR, CARDIOS, icon } from "../ui.js";
import { colunas, linha } from "../graficos.js";

const PERFIL = document.body.dataset.perfil; // "ALUNO" ou "PROFESSOR"
const alunoId = PERFIL === "PROFESSOR" ? paramNumero("aluno") : null;
const caminho = PERFIL === "PROFESSOR" ? `/professor/alunos/${alunoId}/estatisticas` : "/aluno/estatisticas";
const conteudo = $("#conteudo");

let periodo = "MESES_3";
let dados = null;
let exercicioEscolhido = null; // id do exercício no gráfico de carga
let pdfPronto = null;          // File já gerado, esperando o toque de "Enviar"

// ---------- Peças ----------

// el("p", { class: "x" }, "texto", outroElemento)
function el(tag, attrs = {}, ...filhos) {
  const e = document.createElement(tag);
  for (const [k, v] of Object.entries(attrs)) {
    if (v != null) e.setAttribute(k, v);
  }
  e.append(...filhos.filter((f) => f != null));
  return e;
}

function card(titulo, ...filhos) {
  return el("section", { class: "card" }, el("div", { class: "card__head" }, el("h2", { class: "card__title" }, titulo)), ...filhos);
}

const diaMes = (iso) => parseDate(iso).toLocaleDateString("pt-BR", { day: "2-digit", month: "2-digit" });
const kg = (n) => `${num(n)} kg`;
// "44 kg × 10" ou, sem carga, "40 reps"
const serie = (semCarga, carga, reps) => (semCarga ? `${reps} reps` : `${kg(carga)} × ${reps}`);

// ---------- Seções ----------

function renderResumo(f, cardio) {
  const porSemana = f.metaSemanal ? `${num(f.mediaPorSemana)} de ${f.metaSemanal}` : num(f.mediaPorSemana);
  const item = (rotulo, valor) => el("div", {}, el("p", { class: "stat__label" }, rotulo), el("p", { class: "stat__value" }, valor));
  return el("section", { class: "card resumo" },
    item("Treinos", String(f.treinos)),
    item("Por semana", porSemana),
    item("Cardio", `${cardio.minutos} min`));
}

function renderFrequencia(f) {
  // Com "Tudo", o gráfico mostra só as últimas 16 semanas (a tabela do PDF tem todas)
  const semanas = f.semanas.slice(-16);
  const caixa = el("div");
  const nota = f.semanas.length > semanas.length ? el("p", { class: "list-item__meta" }, "Mostrando as últimas 16 semanas.") : null;
  const secao = card("Treinos por semana", caixa, nota);
  // Desenha depois de entrar na página, quando já tem largura
  requestAnimationFrame(() => colunas(caixa, semanas.map((s) => ({
    rotulo: diaMes(s.inicio),
    valor: s.treinos,
    dica: `Semana de ${diaMes(s.inicio)}: ${contar(s.treinos, "treino", "treinos")}`,
  })), {
    referencia: f.metaSemanal ? { valor: f.metaSemanal, nome: "meta" } : null,
    rotulo: `Treinos por semana. Média de ${num(f.mediaPorSemana)} por semana.`,
  }));
  return secao;
}

function renderEvolucao(exercicios) {
  if (!exercicios.some((e) => e.id === exercicioEscolhido)) exercicioEscolhido = exercicios[0].id;

  const escolha = el("select", { class: "input", "aria-label": "Exercício" });
  for (const e of exercicios) {
    const opcao = el("option", { value: e.id }, e.nome);
    if (e.id === exercicioEscolhido) opcao.selected = true;
    escolha.append(opcao);
  }
  const corpo = el("div", { class: "evolucao" });
  const secao = card("Evolução por exercício", escolha, corpo);

  const desenhar = () => {
    const e = exercicios.find((x) => x.id === exercicioEscolhido);
    const grafico = el("div");
    const primeiro = e.pontos[0];
    const ultimo = e.pontos.at(-1);
    const variacao = e.variacao == null ? null
      : `${e.variacao > 0 ? "+" : ""}${num(e.variacao)} ${e.semCarga ? "reps" : "kg"}`;

    const linhas = [
      e.pontos.length > 1
        ? el("p", {}, `De ${serie(e.semCarga, primeiro.carga, primeiro.reps)} para ${serie(e.semCarga, ultimo.carga, ultimo.reps)} `,
            el("span", { class: `badge ${e.variacao > 0 ? "badge--ok" : "badge--neutral"}` }, variacao))
        : el("p", {}, `Um treino no período: ${serie(e.semCarga, ultimo.carga, ultimo.reps)}.`),
      el("p", { class: "list-item__meta" },
        `Recorde: ${serie(e.semCarga, e.recorde.carga, e.recorde.reps)} em ${diaMes(e.recorde.data)}`
        + (e.cargaPorHalter ? " · carga por halter" : "")),
    ];

    // Tabela com todas as séries: o mesmo dado do gráfico, em texto
    const tabela = el("table", { class: "tabela" },
      el("thead", {}, el("tr", {}, el("th", {}, "Data"), el("th", {}, "Séries de trabalho"))),
      el("tbody", {}, ...[...e.pontos].reverse().map((p) => el("tr", {},
        el("td", {}, diaMes(p.data)),
        el("td", {}, p.series.map((s) => (e.semCarga ? `${s.reps}` : `${num(s.carga)} × ${s.reps}`)).join(", "))))));
    const detalhes = el("details", { class: "detalhes" }, el("summary", {}, "Ver todos os treinos"), tabela);

    corpo.replaceChildren(grafico, ...linhas, detalhes);
    linha(grafico, e.pontos.map((p) => ({
      data: parseDate(p.data),
      valor: e.semCarga ? p.reps : p.carga,
      dica: `${diaMes(p.data)}: ${serie(e.semCarga, p.carga, p.reps)}`,
    })), {
      unidade: e.semCarga ? "reps" : "kg",
      rotulo: `${e.nome}: melhor série de cada treino. ${linhas[0].textContent}`,
    });
  };
  escolha.addEventListener("change", () => {
    exercicioEscolhido = Number(escolha.value);
    desenhar();
  });
  requestAnimationFrame(desenhar);
  return secao;
}

function renderRecordes(exercicios) {
  const lista = el("ul", { class: "list" }, ...[...exercicios]
    .sort((a, b) => a.nome.localeCompare(b.nome, "pt-BR"))
    .map((e) => el("li", {}, el("div", { class: "list-item" }, el("div", { class: "list-item__body" },
      el("span", { class: "list-item__title" }, e.nome),
      el("span", { class: "list-item__meta" }, `${serie(e.semCarga, e.recorde.carga, e.recorde.reps)} em ${diaMes(e.recorde.data)}`
        + (e.cargaPorHalter ? " · por halter" : "")))))));
  return card("Recordes", lista);
}

function renderAtencao(a) {
  const itens = [];
  for (const e of a.estagnados) {
    itens.push(aviso("Carga parada", `${e.exercicio}: ${e.treinos} treinos seguidos sem passar de ${kg(e.carga)}${e.cargaPorHalter ? " por halter" : ""}.`));
  }
  for (const f of a.abaixoDaFaixa) {
    itens.push(aviso("Abaixo da faixa", `${f.exercicio}: menos de ${f.repsMin} repetições em ${f.vezes} de ${f.treinos} treinos (média de ${num(f.mediaReps)}; a faixa é ${f.repsMin}–${f.repsMax}).`));
  }
  for (const d of a.dores) {
    const onde = d.locais.map((l) => (l === "OUTRO" ? d.outroLocal || "outro local" : LOCAIS_DOR[l])).join(", ");
    itens.push(aviso("Dor relatada", `${diaMes(d.data)}, treino ${d.treinoLetra}: nível ${d.nivel} de 10${onde ? `, no ${onde}` : ""}.`));
  }
  if (!itens.length) {
    itens.push(el("p", { class: "list-item__meta" }, "Nada para apontar no período: nenhuma carga parada, nenhum exercício abaixo da faixa e nenhuma dor relatada."));
  }
  return card("Pontos de atenção", el("div", { class: "atencao" }, ...itens));
}

function aviso(titulo, texto) {
  return el("div", { class: "callout callout--pain" }, icon("alert"),
    el("span", {}, el("strong", {}, titulo), texto));
}

function renderCardio(c) {
  const lista = el("ul", { class: "list" }, ...c.porTipo.map((t) => el("li", {}, el("div", { class: "list-item" },
    el("div", { class: "list-item__body" },
      el("span", { class: "list-item__title" }, CARDIOS[t.tipo]?.nome ?? t.tipo),
      el("span", { class: "list-item__meta" }, `${t.minutos} min em ${contar(t.vezes, "vez", "vezes")}`))))));
  return card("Cardio", el("p", {}, `${c.minutos} minutos em ${contar(c.vezes, "cardio", "cardios")}.`), lista);
}

function renderPdf() {
  const botao = el("button", { type: "button", class: "btn", id: "baixar-pdf" }, "Baixar PDF");
  const dica = el("p", { class: "list-item__meta", id: "dica-pdf" },
    "Os números do período escolhido, em tabelas, para guardar ou mandar para alguém.");
  if (USE_MOCK) {
    botao.disabled = true;
    dica.textContent = "No modo demonstração não dá para gerar o PDF: ele é feito pelo servidor.";
  }
  botao.addEventListener("click", () => baixarPdf(botao, dica));
  return el("section", { class: "card" }, botao, dica);
}

// ---------- PDF ----------

// No celular: gera, e o próximo toque abre o "Compartilhar" (salvar em Arquivos, mandar no WhatsApp...).
// São dois toques porque o iPhone só abre o Compartilhar logo depois de um toque, e gerar o PDF demora.
// No computador: baixa direto.
async function baixarPdf(botao, dica) {
  if (pdfPronto) {
    try {
      await navigator.share({ files: [pdfPronto], title: "Evolução no AryFit" });
    } catch (e) {
      if (e.name !== "AbortError") dica.textContent = "Não deu para abrir o compartilhar. Tente de novo.";
    }
    return;
  }

  botao.disabled = true;
  botao.textContent = "Gerando PDF…";
  try {
    const res = await fetch(`${API_BASE}${caminho}/pdf?periodo=${periodo}`, { credentials: "same-origin" });
    if (res.status === 401) {
      const login = new URL(PAGINA_DE_LOGIN);
      login.searchParams.set("voltar", location.pathname + location.search);
      return irPara(login.href);
    }
    if (!res.ok) throw new Error(String(res.status));
    const nome = `aryfit-evolucao-${dados.fim}.pdf`;
    const arquivo = new File([await res.blob()], nome, { type: "application/pdf" });

    const celular = matchMedia("(pointer: coarse)").matches;
    if (celular && navigator.canShare?.({ files: [arquivo] })) {
      pdfPronto = arquivo;
      botao.textContent = "Enviar PDF";
      dica.textContent = "PDF pronto. Toque em Enviar PDF para salvar ou mandar.";
    } else {
      const link = el("a", { href: URL.createObjectURL(arquivo), download: nome });
      link.click();
      setTimeout(() => URL.revokeObjectURL(link.href), 10000);
      botao.textContent = "Baixar PDF";
      dica.textContent = "PDF baixado.";
    }
  } catch {
    botao.textContent = "Baixar PDF";
    dica.textContent = "Não foi possível gerar o PDF. Confira a internet e tente de novo.";
  } finally {
    botao.disabled = false;
  }
}

// ---------- Página ----------

function marcarPeriodo() {
  for (const b of document.querySelectorAll("[data-periodo]")) {
    if (b.dataset.periodo === periodo) b.setAttribute("aria-current", "true");
    else b.removeAttribute("aria-current");
  }
}

// Monta a tela com os dados que já vieram
function montar() {
  pdfPronto = null; // a tela vai ser refeita: o botão volta a "Baixar PDF"
  if (PERFIL === "PROFESSOR") {
    $("#titulo").textContent = `Evolução de ${dados.aluno.nome}`;
    document.title = `Evolução de ${dados.aluno.nome}`;
  }
  $("#contexto").textContent = `${diaMes(dados.inicio)} a ${diaMes(dados.fim)}`;

  if (dados.frequencia.treinos === 0) {
    conteudo.replaceChildren(
      el("div", { class: "card state-msg" }, el("p", {}, "Nenhum treino registrado neste período.")),
      renderPdf());
    return;
  }
  const partes = [renderResumo(dados.frequencia, dados.cardio), renderFrequencia(dados.frequencia)];
  if (dados.exercicios.length) partes.push(renderEvolucao(dados.exercicios));
  partes.push(renderAtencao(dados.atencao));
  if (dados.exercicios.length) partes.push(renderRecordes(dados.exercicios));
  if (dados.cardio.vezes) partes.push(renderCardio(dados.cardio));
  partes.push(renderPdf());
  conteudo.replaceChildren(...partes);
}

async function carregar() {
  showLoading(conteudo);
  pdfPronto = null;
  try {
    dados = await api.get(`${caminho}?periodo=${periodo}`);
    montar();
  } catch (e) {
    if (e.status === 404) return showError(conteudo, e.message);
    showError(conteudo, "Não foi possível carregar as estatísticas. Confira a internet e tente de novo.", carregar);
  }
}

for (const b of document.querySelectorAll("[data-periodo]")) {
  b.addEventListener("click", () => {
    if (b.dataset.periodo === periodo) return;
    periodo = b.dataset.periodo;
    marcarPeriodo();
    carregar();
  });
}

// Girar o celular muda a largura: redesenha os gráficos, sem buscar de novo.
// Só a largura importa: no iPhone, a barra do Safari mudando de altura também dispara "resize".
let larguraAntes = innerWidth;
let redesenho;
addEventListener("resize", () => {
  if (innerWidth === larguraAntes) return;
  larguraAntes = innerWidth;
  clearTimeout(redesenho);
  redesenho = setTimeout(() => dados && montar(), 200);
});

async function iniciar() {
  await exigirPerfil(PERFIL);
  if (PERFIL === "PROFESSOR") {
    if (!alunoId) return irPara("alunos.html");
    $("#voltar").href = `aluno-ficha.html?id=${alunoId}`;
  }
  marcarPeriodo();
  carregar();
}

iniciar();
