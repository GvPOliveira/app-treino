// Página: estatísticas de evolução (aluno/estatisticas.html e professora/estatisticas.html?aluno=ID)
// Dados: GET /aluno/estatisticas ou GET /professor/alunos/{id}/estatisticas, com ?periodo=;
//        o peso vem de GET /aluno/medidas ou /professor/alunos/{id}/medidas
//
// A ordem da tela responde três perguntas: está treinando com constância? Está evoluindo?
// O que merece atenção?
// PDF:   o mesmo caminho + /pdf (gerado no backend)
//
// A mesma tela serve aos dois perfis: o <body data-perfil="..."> diz quem é.

import { api, irPara, PAGINA_DE_LOGIN } from "../api.js";
import { USE_MOCK, API_BASE } from "../config.js";
import { exigirPerfil } from "../sessao.js";
import { $, num, parseDate, contar, paramNumero, showError, showLoading, LOCAIS_DOR, CARDIOS, icon } from "../ui.js";
import { linha, progressao } from "../graficos.js";

const PERFIL = document.body.dataset.perfil; // "ALUNO" ou "PROFESSOR"
const alunoId = PERFIL === "PROFESSOR" ? paramNumero("aluno") : null;
const caminho = PERFIL === "PROFESSOR" ? `/professor/alunos/${alunoId}/estatisticas` : "/aluno/estatisticas";
const caminhoMedidas = PERFIL === "PROFESSOR" ? `/professor/alunos/${alunoId}/medidas` : "/aluno/medidas";
const conteudo = $("#conteudo");

let periodo = "MESES_3";
let dados = null;
let medidas = null;            // peso e medidas (da mais nova pra mais antiga); null se não deu para buscar
let abertos = new Set();       // exercícios abertos: continuam abertos ao trocar o período ou girar o celular
let diaEscolhido = null;       // dia tocado no calendário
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

const DIA = 24 * 60 * 60 * 1000;
const diaMes = (iso) => parseDate(iso).toLocaleDateString("pt-BR", { day: "2-digit", month: "2-digit" });
const iso = (d) => `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
const maisDias = (isoData, n) => iso(new Date(parseDate(isoData).getTime() + n * DIA + 12 * 60 * 60 * 1000));
const kg = (n) => `${num(n)} kg`;
// "44 kg × 10" ou, sem carga, "40 reps"
const serie = (semCarga, carga, reps) => (semCarga ? `${reps} reps` : `${kg(carga)} × ${reps}`);
const comSinal = (n) => `${n > 0 ? "+" : n < 0 ? "−" : ""}${num(Math.abs(n))}`;

// Como cada situação aparece: cor, ícone e nome (a cor nunca vem sozinha)
const SITUACOES = {
  EVOLUINDO: { classe: "badge--ok", icone: "arrow-up", nome: "Evoluindo" },
  MANTENDO: { classe: "badge--neutral", icone: null, nome: "Mantendo" },
  SEM_PROGRESSO: { classe: "badge--warn", icone: "alert", nome: "Sem progresso" },
  NOVO: { classe: "badge--neutral", icone: null, nome: "1º treino" },
};

function selo(situacao) {
  const s = SITUACOES[situacao];
  return el("span", { class: `badge ${s.classe}` }, s.icone ? icon(s.icone, "icon icon--sm") : null, s.nome);
}

// ---------- Seções ----------

// Peso no período, das medidas: o último e quanto mudou desde o primeiro do período
function pesoNoPeriodo() {
  if (!medidas) return null;
  const pesos = medidas.filter((m) => m.pesoKg != null && m.data <= dados.fim).reverse(); // do mais antigo pro mais novo
  if (!pesos.length) return { pontos: [], ultimo: null, variacao: null };
  const noPeriodo = pesos.filter((m) => m.data >= dados.inicio);
  const ultimo = pesos.at(-1);
  const variacao = noPeriodo.length > 1 ? ultimo.pesoKg - noPeriodo[0].pesoKg : null;
  return { pontos: noPeriodo, ultimo, variacao };
}

// Semanas em que bateu a meta. Uma semana cortada pelo período (a primeira, que começa no meio,
// e a de hoje, que não acabou) só conta se a meta já veio: não dá pra cobrar a semana inteira dela.
function semanasNaMeta(f) {
  if (!f.metaSemanal) return null;
  const inteira = (s) => s.inicio >= dados.inicio && maisDias(s.inicio, 6) <= dados.fim;
  const contadas = f.semanas.filter((s) => inteira(s) || s.treinos >= f.metaSemanal);
  return { batidas: contadas.filter((s) => s.treinos >= f.metaSemanal).length, total: contadas.length };
}

function renderResumo() {
  const f = dados.frequencia;
  const exercicios = dados.exercicios;
  const evoluindo = exercicios.filter((e) => e.situacao === "EVOLUINDO");
  const parados = exercicios.filter((e) => e.situacao === "SEM_PROGRESSO");
  const comparaveis = exercicios.filter((e) => e.situacao !== "NOVO");

  const bloco = (rotulo, valor, detalhe) => el("div", { class: "painel__item" },
    el("p", { class: "stat__label" }, rotulo),
    el("p", { class: "stat__value" }, valor),
    detalhe ? el("p", { class: "painel__detalhe" }, detalhe) : null);

  const itens = [
    bloco("Treinos", String(f.treinos), contar(f.semanas.length, "semana", "semanas")),
    bloco("Por semana", num(f.mediaPorSemana), f.metaSemanal ? `meta: ${f.metaSemanal}` : null),
  ];
  if (comparaveis.length) {
    itens.push(bloco("Evoluindo", `${evoluindo.length} de ${comparaveis.length}`, "exercícios"));
  }
  const peso = pesoNoPeriodo();
  if (peso?.ultimo) {
    itens.push(bloco("Peso", kg(peso.ultimo.pesoKg),
      peso.variacao != null ? `${comSinal(peso.variacao)} kg no período` : `em ${diaMes(peso.ultimo.data)}`));
  } else {
    itens.push(bloco("Cardio", `${dados.cardio.minutos} min`, contar(dados.cardio.vezes, "vez", "vezes")));
  }

  // A leitura dos números, numa frase
  const frases = [];
  const meta = semanasNaMeta(f);
  if (meta?.total) {
    frases.push(`Meta de ${f.metaSemanal} treinos batida em ${meta.batidas} de ${contar(meta.total, "semana completa", "semanas completas")}.`);
  } else if (meta) {
    const semana = f.semanas.at(-1);
    frases.push(`Semana em andamento: ${semana.treinos} de ${f.metaSemanal} treinos.`);
  }
  if (comparaveis.length && evoluindo.length === comparaveis.length) {
    frases.push(comparaveis.length === 1 ? "O exercício evoluiu no período." : "Todos os exercícios evoluíram no período.");
  } else if (evoluindo.length) {
    frases.push(`${contar(evoluindo.length, "exercício evoluiu", "exercícios evoluíram")} no período.`);
  }
  if (parados.length) {
    frases.push(`Sem progresso: ${parados.map((e) => e.nome).join(", ")}.`);
  }
  if (dados.atencao.dores.length) {
    frases.push(`${contar(dados.atencao.dores.length, "dor relatada", "dores relatadas")}.`);
  }

  return el("section", { class: "card" },
    el("div", { class: "painel" }, ...itens),
    frases.length ? el("p", { class: "painel__frase" }, frases.join(" ")) : null);
}

// Calendário: uma linha por semana (segunda a domingo), a letra do treino em cada dia treinado
function renderConstancia() {
  const f = dados.frequencia;
  const porDia = new Map(f.dias.map((d) => [d.data, d.treinos]));
  const semanas = f.semanas.slice(-16);
  const hoje = dados.fim;
  const legenda = el("p", { class: "calendario__legenda", "aria-live": "polite" }, "Toque num dia com treino para ver qual foi.");

  const grade = el("div", { class: "calendario", role: "group", "aria-label": `Dias com treino: ${contar(f.treinos, "treino", "treinos")} no período.` });
  for (const nome of ["S", "T", "Q", "Q", "S", "S", "D"]) grade.append(el("span", { class: "calendario__cab", "aria-hidden": "true" }, nome));
  grade.append(el("span", { class: "calendario__cab", "aria-hidden": "true" }, f.metaSemanal ? "Meta" : "Total"));

  let mesAnterior = null;
  for (const semana of semanas) {
    // O mês aparece antes da primeira semana e da semana em que um mês novo começa
    const diasNoPeriodo = [0, 1, 2, 3, 4, 5, 6].map((i) => maisDias(semana.inicio, i)).filter((d) => d >= dados.inicio && d <= hoje);
    const mes = diasNoPeriodo.length ? diasNoPeriodo.at(-1).slice(0, 7) : null;
    if (mes && mes !== mesAnterior) {
      grade.append(el("span", { class: "calendario__mes", "aria-hidden": "true" },
        parseDate(`${mes}-01`).toLocaleDateString("pt-BR", { month: "long" })));
      mesAnterior = mes;
    }
    for (let i = 0; i < 7; i++) {
      const data = maisDias(semana.inicio, i);
      const nomeDoDia = parseDate(data).toLocaleDateString("pt-BR", { weekday: "short", day: "2-digit", month: "2-digit" }).replace(".", "");
      const treinos = porDia.get(data);
      const classes = ["calendario__dia"];
      if (data === hoje) classes.push("calendario__dia--hoje");
      if (data < dados.inicio || data > hoje) {
        grade.append(el("span", { class: [...classes, "calendario__dia--fora"].join(" "), "aria-hidden": "true" }));
      } else if (treinos) {
        const texto = `${nomeDoDia}: ${treinos.map((t) => t.nome).join(" e ")}`;
        const botao = el("button", { type: "button", class: [...classes, "calendario__dia--treino"].join(" "), "aria-label": texto },
          treinos.map((t) => t.letra).join(""));
        botao.addEventListener("click", () => {
          diaEscolhido = data;
          for (const b of grade.querySelectorAll("[aria-pressed]")) b.setAttribute("aria-pressed", "false");
          botao.setAttribute("aria-pressed", "true");
          legenda.textContent = texto.charAt(0).toUpperCase() + texto.slice(1);
        });
        botao.setAttribute("aria-pressed", "false");
        grade.append(botao);
        if (data === diaEscolhido) requestAnimationFrame(() => botao.click());
      } else {
        grade.append(el("span", { class: classes.join(" "), "aria-label": `${nomeDoDia}: sem treino` }, String(parseDate(data).getDate())));
      }
    }
    const bateu = f.metaSemanal && semana.treinos >= f.metaSemanal;
    grade.append(el("span", {
      class: `calendario__total${bateu ? " calendario__total--meta" : ""}`,
      "aria-label": `Semana de ${diaMes(semana.inicio)}: ${contar(semana.treinos, "treino", "treinos")}${bateu ? ", meta batida" : ""}`,
    }, f.metaSemanal ? `${semana.treinos}/${f.metaSemanal}` : String(semana.treinos), bateu ? icon("check", "icon icon--sm") : null));
  }

  const nota = f.semanas.length > semanas.length ? el("p", { class: "list-item__meta" }, "Mostrando as últimas 16 semanas.") : null;
  return card("Constância", grade, legenda, nota);
}

// Texto curto do que mudou no período: "40 kg × 8 → 42,5 kg × 9"
function mudanca(e) {
  const antes = serie(e.semCarga, e.pontos[0].carga, e.pontos[0].reps);
  const agora = serie(e.semCarga, e.pontos.at(-1).carga, e.pontos.at(-1).reps);
  return antes === agora ? agora : `${antes} → ${agora}`;
}

// A linha embaixo do nome: o que mudou ou, parado, há quanto tempo
function resumoDoExercicio(e) {
  if (e.situacao === "SEM_PROGRESSO") {
    return `${serie(e.semCarga, e.recorde.carga, e.recorde.reps)} há ${e.treinosSemPassar} treinos`;
  }
  return mudanca(e);
}

function renderExercicio(e) {
  const resumo = el("summary", { class: "exercicio__resumo" },
    el("span", { class: "exercicio__corpo" },
      el("span", { class: "exercicio__linha" }, el("span", { class: "list-item__title" }, e.nome), selo(e.situacao)),
      el("span", { class: "list-item__meta" }, resumoDoExercicio(e))),
    icon("chevron-down", "icon exercicio__seta"));

  const grafico = el("div", { class: "exercicio__grafico" });
  const textos = [];
  if (e.situacao === "SEM_PROGRESSO") {
    textos.push(`${e.treinosSemPassar} treinos seguidos sem passar de ${serie(e.semCarga, e.recorde.carga, e.recorde.reps)}.`);
  }
  textos.push(`Recorde: ${serie(e.semCarga, e.recorde.carga, e.recorde.reps)} em ${diaMes(e.recorde.data)}${e.cargaPorHalter ? " (por halter)" : ""}.`);
  if (e.repsMin && e.repsMax) {
    textos.push(e.repsMin === e.repsMax ? `Previsto: ${e.repsMax} repetições.` : `Faixa prevista: ${e.repsMin} a ${e.repsMax} repetições.`);
  }

  // Tabela com todas as séries: o mesmo dado do gráfico, em texto
  const tabela = el("table", { class: "tabela" },
    el("thead", {}, el("tr", {}, el("th", {}, "Data"), el("th", {}, "Séries de trabalho"))),
    el("tbody", {}, ...[...e.pontos].reverse().map((p) => el("tr", {},
      el("td", {}, diaMes(p.data)),
      el("td", {}, p.series.map((s) => (e.semCarga ? `${s.reps}` : `${num(s.carga)} × ${s.reps}`)).join(", "))))));

  const legenda = e.pontos.length > 1
    ? el("p", { class: "grafico-legenda", "aria-hidden": "true" },
      el("span", { class: "grafico-legenda__ponto" }, "melhor série do treino"),
      e.semCarga ? null : el("span", { class: "grafico-legenda__recorde" }, "recorde"),
      e.repsMin ? el("span", { class: "grafico-legenda__faixa" }, "faixa de repetições") : null)
    : null;

  const detalhes = el("details", { class: "exercicio" }, resumo,
    el("div", { class: "exercicio__detalhe" },
      e.pontos.length > 1 ? grafico : null,
      legenda,
      ...textos.map((t) => el("p", { class: "exercicio__texto" }, t)),
      el("details", { class: "detalhes" }, el("summary", {}, "Ver todos os treinos"), tabela)));

  const desenhar = () => {
    if (e.pontos.length < 2) return;
    const recorde = e.pontos.findLastIndex((p) => p.data === e.recorde.data && p.carga === e.recorde.carga && p.reps === e.recorde.reps);
    progressao(grafico, e.pontos.map((p, i) => ({
      data: parseDate(p.data),
      carga: p.carga,
      reps: p.reps,
      recorde: i === recorde,
      dica: `${diaMes(p.data)}: ${serie(e.semCarga, p.carga, p.reps)}${i === recorde ? " (recorde)" : ""}`,
    })), {
      semCarga: e.semCarga,
      repsMin: e.repsMin,
      repsMax: e.repsMax,
      rotulo: `${e.nome}: melhor série de cada treino, de ${mudanca(e)}. ${SITUACOES[e.situacao].nome}.`,
    });
  };
  detalhes.addEventListener("toggle", () => {
    if (detalhes.open) {
      abertos.add(e.id);
      desenhar(); // só agora o gráfico tem largura
    } else {
      abertos.delete(e.id);
    }
  });
  if (abertos.has(e.id)) detalhes.open = true;
  return detalhes;
}

// Os exercícios agrupados pelo treino da rotina (A, B, C), na ordem da rotina
function renderExercicios(exercicios) {
  const grupos = new Map();
  for (const e of exercicios) {
    const chave = e.treino?.id ?? 0;
    if (!grupos.has(chave)) grupos.set(chave, { nome: e.treino?.nome ?? "Outros", itens: [] });
    grupos.get(chave).itens.push(e);
  }
  const explicacao = el("p", { class: "list-item__meta" },
    "A melhor série de cada treino: mais carga ou, com a mesma carga, mais repetições. Toque num exercício para ver o gráfico.");
  const partes = [];
  for (const g of grupos.values()) {
    partes.push(el("h3", { class: "grupo__titulo" }, g.nome), el("div", { class: "grupo" }, ...g.itens.map(renderExercicio)));
  }
  return card("Exercícios", explicacao, ...partes);
}

function renderAtencao(a) {
  const itens = [];
  for (const d of a.dores) {
    const onde = d.locais.map((l) => (l === "OUTRO" ? d.outroLocal || "outro local" : LOCAIS_DOR[l])).join(", ");
    itens.push(aviso("Dor relatada", `${diaMes(d.data)}, treino ${d.treinoLetra}: nível ${d.nivel} de 10${onde ? `, no ${onde}` : ""}.`));
  }
  for (const e of a.estagnados) {
    itens.push(aviso("Sem progresso", `${e.exercicio}: ${e.treinos} treinos seguidos sem passar de ${serie(e.semCarga, e.carga, e.reps)}${e.cargaPorHalter ? " por halter" : ""}.`));
  }
  for (const f of a.abaixoDaFaixa) {
    itens.push(aviso("Abaixo da faixa", `${f.exercicio}: menos de ${f.repsMin} repetições em ${f.vezes} de ${f.treinos} treinos (média de ${num(f.mediaReps)}; a faixa é ${f.repsMin}–${f.repsMax}).`));
  }
  if (!itens.length) {
    itens.push(el("p", { class: "list-item__meta" }, "Nada para apontar no período: nenhuma dor relatada, nenhum exercício parado e nenhum abaixo da faixa."));
  }
  return card("Pontos de atenção", el("div", { class: "atencao" }, ...itens));
}

function aviso(titulo, texto) {
  return el("div", { class: "callout callout--pain" }, icon("alert"),
    el("span", {}, el("strong", {}, titulo), texto));
}

// Peso no período, com o atalho para a tela de peso e medidas
function renderCorpo() {
  const peso = pesoNoPeriodo();
  const link = el("a", { class: "card__link", href: alunoId ? `medidas.html?aluno=${alunoId}` : "medidas.html" },
    "Peso e medidas", icon("chevron-right"));
  const grafico = el("div");
  let texto;
  if (!peso.ultimo) {
    texto = "Nenhum peso registrado ainda.";
  } else if (peso.pontos.length > 1) {
    texto = `${kg(peso.pontos[0].pesoKg)} em ${diaMes(peso.pontos[0].data)} → ${kg(peso.ultimo.pesoKg)} em ${diaMes(peso.ultimo.data)} (${comSinal(peso.variacao)} kg).`;
    requestAnimationFrame(() => linha(grafico, peso.pontos.map((m) => ({
      data: parseDate(m.data),
      valor: m.pesoKg,
      dica: `${diaMes(m.data)}: ${kg(m.pesoKg)}`,
    })), { unidade: "kg", rotulo: `Peso no período: ${texto}` }));
  } else {
    texto = `Último peso: ${kg(peso.ultimo.pesoKg)} em ${diaMes(peso.ultimo.data)}.`;
  }
  return card("Peso", grafico, el("p", { class: "list-item__meta peso__texto" }, texto), el("div", { class: "card__actions" }, link));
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
  const partes = [renderResumo(), renderConstancia()];
  if (dados.exercicios.length) partes.push(renderExercicios(dados.exercicios));
  partes.push(renderAtencao(dados.atencao));
  if (medidas) partes.push(renderCorpo());
  if (dados.cardio.vezes) partes.push(renderCardio(dados.cardio));
  partes.push(renderPdf());
  conteudo.replaceChildren(...partes);
}

async function carregar() {
  showLoading(conteudo);
  pdfPronto = null;
  try {
    // O peso é buscado uma vez só; se falhar, a página sai sem ele
    const [estatisticas] = await Promise.all([
      api.get(`${caminho}?periodo=${periodo}`),
      medidas ? null : api.get(caminhoMedidas).then((m) => { medidas = m; }, () => {}),
    ]);
    dados = estatisticas;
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
