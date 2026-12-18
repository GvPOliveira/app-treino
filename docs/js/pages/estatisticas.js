// Página: evolução, a visão geral (aluno/estatisticas.html e professora/estatisticas.html?aluno=ID)
// Dados: GET /aluno/estatisticas ou GET /professor/alunos/{id}/estatisticas, com ?periodo=;
//        o peso vem de GET /aluno/medidas ou /professor/alunos/{id}/medidas
// PDF:   o mesmo caminho + /pdf (gerado no backend)
//
// A tela responde três perguntas, nesta ordem: o que merece atenção e como está no geral (resumo),
// está treinando com constância (calendário) e como está cada exercício (lista). O detalhe de um
// exercício, com o gráfico, fica na tela dele (pages/evolucao-exercicio.js): aqui é só o resumo.
//
// A mesma tela serve aos dois perfis: o <body data-perfil="..."> diz quem é.

import { api, irPara, PAGINA_DE_LOGIN } from "../api.js";
import { USE_MOCK, API_BASE } from "../config.js";
import { exigirPerfil } from "../sessao.js";
import { $, num, parseDate, isoLocal, contar, showError, showLoading, LOCAIS_DOR, CARDIOS, icon } from "../ui.js";
import {
  PERFIL, alunoId, el, card, diaMes, kg, serie, comSinal, selo, resumoDoExercicio,
  periodoDoEndereco, abasDePeriodo, enderecoDoExercicio,
} from "../evolucao.js";

const caminho = PERFIL === "PROFESSOR" ? `/professor/alunos/${alunoId}/estatisticas` : "/aluno/estatisticas";
const caminhoMedidas = PERFIL === "PROFESSOR" ? `/professor/alunos/${alunoId}/medidas` : "/aluno/medidas";
const conteudo = $("#conteudo");

let periodo = periodoDoEndereco();
let dados = null;
let medidas = null;      // peso e medidas (da mais nova pra mais antiga); null se não deu para buscar
let diaEscolhido = null; // dia tocado no calendário
let pdfPronto = null;    // File já gerado, esperando o toque de "Enviar"

const DIA = 24 * 60 * 60 * 1000;
// Soma dias a uma data "aaaa-mm-dd" (o meio-dia evita erro na troca de horário de verão)
const maisDias = (data, n) => isoLocal(new Date(parseDate(data).getTime() + n * DIA + 12 * 60 * 60 * 1000));

// ---------- Resumo ----------

// Peso no período, das medidas: o último e quanto mudou desde o primeiro do período
function pesoNoPeriodo() {
  if (!medidas) return null;
  const pesos = medidas.filter((m) => m.pesoKg != null && m.data <= dados.fim).reverse(); // do mais antigo pro mais novo
  if (!pesos.length) return null;
  const noPeriodo = pesos.filter((m) => m.data >= dados.inicio);
  const ultimo = pesos.at(-1);
  return { ultimo, variacao: noPeriodo.length > 1 ? ultimo.pesoKg - noPeriodo[0].pesoKg : null };
}

function renderResumo() {
  const f = dados.frequencia;
  const comparaveis = dados.exercicios.filter((e) => e.situacao !== "NOVO");
  const evoluindo = comparaveis.filter((e) => e.situacao === "EVOLUINDO");

  const bloco = (rotulo, valor, detalhe, href) => el(href ? "a" : "div", { class: `painel__item${href ? " painel__item--link" : ""}`, href },
    el("p", { class: "stat__label" }, rotulo, href ? icon("chevron-right", "icon icon--sm") : null),
    el("p", { class: "stat__value" }, valor),
    detalhe ? el("p", { class: "painel__detalhe" }, detalhe) : null);

  const itens = [
    bloco("Treinos", String(f.treinos), contar(f.semanas.length, "semana", "semanas")),
    bloco("Por semana", num(f.mediaPorSemana), f.metaSemanal ? `meta: ${f.metaSemanal}` : null),
  ];
  if (comparaveis.length) itens.push(bloco("Evoluindo", `${evoluindo.length} de ${comparaveis.length}`, "exercícios"));
  const peso = pesoNoPeriodo();
  const linkMedidas = alunoId ? `medidas.html?aluno=${alunoId}` : "medidas.html";
  if (peso) {
    itens.push(bloco("Peso", kg(peso.ultimo.pesoKg),
      peso.variacao != null ? `${comSinal(peso.variacao)} kg no período` : `em ${diaMes(peso.ultimo.data)}`, linkMedidas));
  } else if (medidas) {
    itens.push(bloco("Peso", "—", "nenhum registrado", linkMedidas));
  }

  return el("section", { class: "card" }, el("div", { class: "painel" }, itens), renderAtencao());
}

// Pontos de atenção, dentro do resumo: quem abre a tela vê logo o que precisa de cuidado.
// Os de um exercício levam à tela dele.
function renderAtencao() {
  const a = dados.atencao;
  const itens = [];
  const item = (titulo, texto, href) => el("li", {}, el(href ? "a" : "div", { class: "list-item atencao-item", href },
    icon("alert", "icon atencao-item__icone"),
    el("span", { class: "list-item__body" }, el("span", { class: "list-item__title" }, titulo), el("span", { class: "list-item__meta" }, texto)),
    href ? icon("chevron-right") : null));

  for (const d of a.dores) {
    const onde = d.locais.map((l) => (l === "OUTRO" ? d.outroLocal || "outro local" : LOCAIS_DOR[l])).join(", ");
    itens.push(item(`Dor nível ${d.nivel} de 10${onde ? `, no ${onde}` : ""}`, `${diaMes(d.data)}, treino ${d.treinoLetra}`));
  }
  for (const e of a.estagnados) {
    itens.push(item(e.exercicio,
      `Sem progresso há ${e.treinos} treinos: não passou de ${serie(e.semCarga, e.carga, e.reps, e.porTempo)}${e.cargaPorHalter ? " por halter" : ""}`,
      enderecoDoExercicio(e.exercicioId, periodo)));
  }
  for (const f of a.abaixoDaFaixa) {
    itens.push(item(f.exercicio,
      f.porTempo
        ? `Abaixo da faixa em ${f.vezes} de ${f.treinos} treinos: média de ${num(f.mediaReps)} s, a faixa é de ${f.repsMin} a ${f.repsMax} s`
        : `Abaixo da faixa em ${f.vezes} de ${f.treinos} treinos: média de ${num(f.mediaReps)} repetições, a faixa é de ${f.repsMin} a ${f.repsMax}`,
      enderecoDoExercicio(f.exercicioId, periodo)));
  }

  const titulo = el("h3", { class: "atencao__titulo" }, "Atenção");
  if (!itens.length) {
    return el("div", { class: "atencao" }, titulo, el("p", { class: "list-item__meta" }, "Nada para apontar no período: nenhuma dor, nenhum exercício parado ou abaixo da faixa."));
  }
  return el("div", { class: "atencao" }, titulo, el("ul", { class: "list" }, itens));
}

// ---------- Constância ----------

// Semanas em que bateu a meta. Uma semana cortada pelo período (a primeira, que começa no meio,
// e a de hoje, que não acabou) só conta se a meta já veio: não dá pra cobrar a semana inteira dela.
function semanasNaMeta(f) {
  if (!f.metaSemanal) return null;
  const inteira = (s) => s.inicio >= dados.inicio && maisDias(s.inicio, 6) <= dados.fim;
  const contadas = f.semanas.filter((s) => inteira(s) || s.treinos >= f.metaSemanal);
  return { batidas: contadas.filter((s) => s.treinos >= f.metaSemanal).length, total: contadas.length };
}

function fraseDaMeta(f) {
  const meta = semanasNaMeta(f);
  if (!meta) return null;
  if (meta.total) {
    return `Meta de ${f.metaSemanal} treinos batida em ${meta.batidas} de ${contar(meta.total, "semana completa", "semanas completas")}.`;
  }
  return `Semana em andamento: ${f.semanas.at(-1).treinos} de ${f.metaSemanal} treinos.`;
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
        const botao = el("button", { type: "button", class: [...classes, "calendario__dia--treino"].join(" "), "aria-label": texto, "aria-pressed": "false" },
          treinos.map((t) => t.letra).join(""));
        botao.addEventListener("click", () => {
          diaEscolhido = data;
          for (const b of grade.querySelectorAll("[aria-pressed]")) b.setAttribute("aria-pressed", "false");
          botao.setAttribute("aria-pressed", "true");
          legenda.textContent = texto.charAt(0).toUpperCase() + texto.slice(1);
        });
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

  const frase = fraseDaMeta(f);
  const nota = f.semanas.length > semanas.length ? el("p", { class: "list-item__meta" }, "Mostrando as últimas 16 semanas.") : null;
  // O cardio é parte da constância: uma linha só, embaixo do calendário
  const c = dados.cardio;
  const cardio = c.vezes
    ? el("p", { class: "constancia__cardio" }, el("strong", {}, "Cardio: "),
      `${c.minutos} min em ${contar(c.vezes, "vez", "vezes")} (${c.porTipo.map((t) => `${(CARDIOS[t.tipo]?.nome ?? t.tipo).toLowerCase()} ${t.minutos} min`).join(", ")}).`)
    : null;
  return card("Constância", frase ? el("p", { class: "constancia__frase" }, frase) : null, grade, legenda, nota, cardio);
}

// ---------- Exercícios ----------

// A lista, agrupada pelo treino da rotina (A, B, C), na ordem da rotina. Tocar abre a tela do exercício.
function renderExercicios(exercicios) {
  const grupos = new Map();
  for (const e of exercicios) {
    const chave = e.treino?.id ?? 0;
    if (!grupos.has(chave)) grupos.set(chave, { nome: e.treino?.nome ?? "Outros", itens: [] });
    grupos.get(chave).itens.push(e);
  }
  const partes = [el("p", { class: "list-item__meta" }, "A melhor série de cada treino: mais carga ou, com a mesma carga, mais repetições.")];
  for (const g of grupos.values()) {
    partes.push(el("h3", { class: "grupo__titulo" }, g.nome), el("ul", { class: "list" }, g.itens.map((e) => el("li", {},
      el("a", { class: "list-item", href: enderecoDoExercicio(e.id, periodo) },
        el("span", { class: "list-item__body" },
          el("span", { class: "exercicio__linha" }, el("span", { class: "list-item__title" }, e.nome), selo(e.situacao)),
          el("span", { class: "list-item__meta" }, resumoDoExercicio(e))),
        icon("chevron-right"))))));
  }
  return card("Exercícios", ...partes);
}

// ---------- PDF ----------

function renderPdf() {
  const botao = el("button", { type: "button", class: "btn btn--outline", id: "baixar-pdf" }, "Baixar PDF");
  const dica = el("p", { class: "list-item__meta", id: "dica-pdf" },
    "Os números do período escolhido, em tabelas, para guardar ou mandar para alguém.");
  if (USE_MOCK) {
    botao.disabled = true;
    dica.textContent = "No modo demonstração não dá para gerar o PDF: ele é feito pelo servidor.";
  }
  botao.addEventListener("click", () => baixarPdf(botao, dica));
  return el("section", { class: "pdf" }, botao, dica);
}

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

async function iniciar() {
  await exigirPerfil(PERFIL);
  if (PERFIL === "PROFESSOR") {
    if (!alunoId) return irPara("alunos.html");
    $("#voltar").href = `aluno-ficha.html?id=${alunoId}`;
  }
  abasDePeriodo(periodo, (novo) => {
    periodo = novo;
    carregar();
  });
  carregar();
}

iniciar();
