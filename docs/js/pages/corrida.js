// Página: corrida (aluno/corrida.html e professora/corrida.html?aluno=ID)
// Dados: GET /aluno/corridas ou /professor/alunos/{id}/corridas
//        -> { aluno, hoje, plano, semanas, alertas, corridas }
//
// A mesma tela serve aos dois perfis: o <body data-perfil="..."> diz quem é. O aluno registra e
// corrige as corridas (corrida-registrar.html); a professora vê tudo e monta o plano (corrida-plano.html).
//
// A página responde três perguntas, nesta ordem: tem algo errado (alertas de dor)? O que eu tenho
// que correr nesta semana (o plano)? Como estou evoluindo (volume por semana, pace das leves e a lista)?

import { api, irPara } from "../api.js";
import { exigirPerfil } from "../sessao.js";
import { linha } from "../graficos.js";
import { $, fromTemplate, fill, parseDate, dataCurta, contar, paramNumero, showError, toast, LOCAIS_DOR } from "../ui.js";
import { TIPOS_CORRIDA, LOCAIS_CORRIDA, DIAS_DA_SEMANA, km, pace, textoDaPrevista, textoDaFeita } from "../corrida.js";

const PERFIL = document.body.dataset.perfil; // "ALUNO" ou "PROFESSOR"
const alunoId = PERFIL === "PROFESSOR" ? paramNumero("aluno") : null;
const caminho = PERFIL === "PROFESSOR" ? `/professor/alunos/${alunoId}/corridas` : "/aluno/corridas";

const conteudo = $("#conteudo");
let painel = null;
let semanaVista = 1; // a semana do plano que está na tela

const diaMes = (iso) => `${iso.slice(8, 10)}/${iso.slice(5, 7)}`;
const somarDias = (iso, n) => {
  const d = parseDate(iso);
  d.setDate(d.getDate() + n);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
};

// ---------- Alertas ----------

const TITULOS_DE_ALERTA = {
  DOR_ALTA: "Dor acima de 3.",
  DOR_DIA_SEGUINTE: "Dor no dia seguinte.",
  DOR_SUBINDO: "Dor subindo.",
};

function renderAlertas() {
  return painel.alertas.map((a) => {
    const el = fromTemplate("tpl-alerta");
    fill(el, { titulo: TITULOS_DE_ALERTA[a.tipo] ?? "Atenção.", mensagem: a.mensagem });
    return el;
  });
}

// ---------- Plano ----------

function renderSemPlano() {
  const card = fromTemplate("tpl-sem-plano");
  if (PERFIL === "PROFESSOR") {
    fill(card, { texto: `${painel.aluno.nome} ainda não tem plano de corrida. Monte um do zero ou comece de um modelo.` });
    const botao = card.querySelector('[data-link="montar-plano"]');
    botao.href = `corrida-plano.html?aluno=${alunoId}`;
    botao.classList.remove("is-hidden");
  } else {
    fill(card, { texto: "Sua professora ainda não montou um plano de corrida. Enquanto isso, registre as corridas que fizer: ela acompanha por aqui." });
  }
  return card;
}

// "Semana 3 de 8", "Começa em 21/12" ou "Concluído"
function situacaoDoPlano(plano) {
  if (plano.semanaAtual < 1) return `Começa em ${diaMes(plano.dataInicio)}`;
  if (plano.semanaAtual > plano.totalSemanas) return "Concluído";
  return `Semana ${plano.semanaAtual} de ${plano.totalSemanas}`;
}

function renderPlano() {
  const plano = painel.plano;
  const card = fromTemplate("tpl-plano");
  fill(card, { nome: plano.nome, situacao: situacaoDoPlano(plano), objetivo: plano.objetivo ?? "" });
  card.querySelector('[data-field="objetivo"]').classList.toggle("is-hidden", !plano.objetivo);
  card.querySelector('[data-acao="anterior"]').addEventListener("click", () => mostrarSemana(card, semanaVista - 1));
  card.querySelector('[data-acao="proxima"]').addEventListener("click", () => mostrarSemana(card, semanaVista + 1));
  if (PERFIL === "PROFESSOR") {
    const editar = card.querySelector('[data-link="editar-plano"]');
    editar.href = `corrida-plano.html?aluno=${alunoId}`;
    editar.classList.remove("is-hidden");
  }
  mostrarSemana(card, Math.min(Math.max(plano.semanaAtual, 1), plano.totalSemanas));
  return card;
}

function mostrarSemana(card, numero) {
  const plano = painel.plano;
  semanaVista = numero;
  const semana = plano.semanas[numero - 1];
  const atual = numero === plano.semanaAtual;
  fill(card, {
    semana: `Semana ${numero}${atual ? " (esta)" : ""}`,
    datas: ` · ${diaMes(semana.inicio)} a ${diaMes(semana.fim)}`,
  });
  card.querySelector('[data-acao="anterior"]').disabled = numero <= 1;
  card.querySelector('[data-acao="proxima"]').disabled = numero >= plano.totalSemanas;

  const lista = card.querySelector('[data-role="previstas"]');
  lista.replaceChildren(...semana.corridas.map(renderPrevista));
  const feitas = semana.corridas.filter((c) => c.feita).length;
  fill(card, {
    feitas: semana.corridas.length
      ? `${feitas} de ${contar(semana.corridas.length, "corrida feita", "corridas feitas")} nesta semana do plano.`
      : "Semana sem corrida: descanso.",
  });
}

// O dia que a professora marcou: "Quinta, 17/12", ou "Hoje · quinta, 17/12" se é hoje e ainda não foi feita
function textoDoDia(p) {
  if (!p.data) return "";
  const dia = `${DIAS_DA_SEMANA[p.diaSemana]}, ${diaMes(p.data)}`;
  return p.data === painel.hoje && !p.feita ? `Hoje · ${dia.toLowerCase()}` : dia;
}

function renderPrevista(p) {
  const li = fromTemplate("tpl-prevista");
  const alvo = textoDaPrevista(p);
  const dia = textoDoDia(p);
  fill(li, { dia, tipo: TIPOS_CORRIDA[p.tipo].nome, alvo: alvo ? ` · ${alvo}` : "", descricao: p.descricao ?? "" });
  li.querySelector('[data-field="dia"]').classList.toggle("is-hidden", !dia);
  li.classList.toggle("prevista--hoje", dia.startsWith("Hoje"));
  li.querySelector('[data-field="descricao"]').classList.toggle("is-hidden", !p.descricao);
  const feita = li.querySelector('[data-field="feita"]');
  if (p.feita) {
    li.classList.add("prevista--feita");
    feita.textContent = `Feita ${dataCurta(p.feita.data).toLowerCase()}: ${textoDaFeita(p.feita)}`;
    if (PERFIL === "ALUNO") feita.href = `corrida-registrar.html?id=${p.feita.id}`;
  } else {
    feita.remove();
    if (PERFIL === "ALUNO") {
      const registrar = li.querySelector('[data-link="registrar"]');
      registrar.href = `corrida-registrar.html?prevista=${p.id}`;
      registrar.classList.remove("is-hidden");
      registrar.setAttribute("aria-label", `Registrar: ${TIPOS_CORRIDA[p.tipo].nome}${alvo ? `, ${alvo}` : ""}${dia ? ` (${dia.replace(" · ", ", ")})` : ""}`);
    }
  }
  return li;
}

function renderRegistrarAvulsa() {
  const link = document.createElement("a");
  link.className = painel.plano ? "btn btn--outline" : "btn";
  link.href = "corrida-registrar.html";
  link.textContent = painel.plano ? "Registrar corrida fora do plano" : "Registrar corrida";
  return link;
}

// ---------- Por semana ----------

function renderSemanas() {
  const card = fromTemplate("tpl-semanas");
  const lista = card.querySelector('[data-role="semanas"]');
  const maior = Math.max(...painel.semanas.map((s) => s.km), 1);
  const atual = painel.semanas.at(-1)?.inicio;
  for (const s of [...painel.semanas].reverse()) {
    const li = fromTemplate("tpl-semana");
    const detalhes = [contar(s.corridas, "corrida", "corridas")];
    if (s.paceLeveSeg != null) detalhes.push(`leve ${pace(s.paceLeveSeg)}/km`);
    if (s.variacaoPercentual != null) detalhes.push(`${s.variacaoPercentual > 0 ? "+" : s.variacaoPercentual < 0 ? "−" : ""}${Math.abs(s.variacaoPercentual)}%`);
    if (s.dorMaxima) detalhes.push(`dor até ${s.dorMaxima}`);
    fill(li, {
      semana: s.inicio === atual ? "Esta" : diaMes(s.inicio),
      km: s.corridas ? km(s.km) : "–",
      detalhe: s.corridas ? detalhes.join(" · ") : "Sem corrida",
    });
    li.querySelector('[data-role="barra"]').style.width = `${(s.km / maior) * 100}%`;
    if (s.dorMaxima > 3) li.classList.add("volume__linha--dor");
    li.setAttribute("aria-label", `Semana de ${diaMes(s.inicio)}: ${s.corridas ? `${km(s.km)}, ${detalhes.join(", ")}` : "sem corrida"}`);
    lista.append(li);
  }
  return card;
}

// Depois de o card estar na tela: o gráfico usa a largura dele
function desenharPace(card) {
  const pontos = painel.semanas.filter((s) => s.paceLeveSeg != null);
  if (pontos.length < 2) return;
  const bloco = card.querySelector('[data-role="pace"]');
  bloco.classList.remove("is-hidden");
  linha(bloco.querySelector('[data-role="grafico"]'), pontos.map((s) => ({
    data: parseDate(s.inicio),
    valor: s.paceLeveSeg,
    dica: `Semana de ${diaMes(s.inicio)}: ${pace(s.paceLeveSeg)}/km`,
  })), { rotulo: "Pace médio das corridas leves por semana", formatar: (v) => pace(v) });
}

// ---------- Corridas ----------

function textoDaDor(c) {
  const partes = [];
  if (c.dorNivel) {
    const locais = c.dorLocais.map((l) => (l === "OUTRO" ? c.dorOutroLocal ?? LOCAIS_DOR.OUTRO : LOCAIS_DOR[l]));
    partes.push(`Dor ${c.dorNivel}/10${locais.length ? ` (${locais.join(" e ")})` : ""}`);
  } else if (c.dorNivel === 0) {
    partes.push("Sem dor");
  }
  if (c.dorDiaSeguinte != null) partes.push(`no dia seguinte ${c.dorDiaSeguinte}/10`);
  return partes.join(", ");
}

// Pede a dor do dia seguinte até 3 dias depois da corrida (o "dia seguinte" já chegou)
const pedeDiaSeguinte = (c) => c.dorDiaSeguinte == null && c.data < painel.hoje && c.data >= somarDias(painel.hoje, -3);

function renderCorrida(c) {
  const li = fromTemplate("tpl-corrida");
  const como = [LOCAIS_CORRIDA[c.local], c.esforco ? `esforço ${c.esforco}/10` : null].filter(Boolean).join(" · ");
  fill(li, {
    titulo: `${dataCurta(c.data)} · ${TIPOS_CORRIDA[c.tipo].nome}`,
    doPlano: c.prevista ? `Plano, sem. ${c.prevista.semana}` : "",
    numeros: textoDaFeita(c),
    previsto: c.prevista ? `Previsto: ${TIPOS_CORRIDA[c.prevista.tipo].nome.toLowerCase()}${textoDaPrevista(c.prevista) ? `, ${textoDaPrevista(c.prevista)}` : ""}` : "",
    como,
    dor: textoDaDor(c),
    observacao: c.observacao ?? "",
  });
  li.querySelector('[data-field="doPlano"]').classList.toggle("is-hidden", !c.prevista);
  for (const campo of ["previsto", "dor", "observacao"]) {
    li.querySelector(`[data-field="${campo}"]`).classList.toggle("is-hidden", !li.querySelector(`[data-field="${campo}"]`).textContent);
  }
  if (c.dorNivel > 3 || c.dorDiaSeguinte > 3) li.querySelector('[data-field="dor"]').classList.add("corrida__dor--alta");

  const link = li.querySelector(".corrida__link");
  if (PERFIL === "ALUNO") {
    link.href = `corrida-registrar.html?id=${c.id}`;
    link.setAttribute("aria-label", `Corrigir a corrida de ${dataCurta(c.data)}`);
    if (pedeDiaSeguinte(c)) {
      const pedir = li.querySelector('[data-link="dia-seguinte"]');
      pedir.href = `corrida-registrar.html?id=${c.id}#dia-seguinte`;
      pedir.classList.remove("is-hidden");
    }
  } else {
    // A professora só vê: a linha não é link e não tem a seta
    link.removeAttribute("href");
    li.querySelector(".corrida__seta").remove();
  }
  return li;
}

function renderCorridas() {
  const card = fromTemplate("tpl-corridas");
  card.querySelector('[data-role="corridas"]').append(...painel.corridas.map(renderCorrida));
  return card;
}

// ---------- Tela ----------

function render() {
  const partes = [...renderAlertas(), painel.plano ? renderPlano() : renderSemPlano()];
  if (PERFIL === "ALUNO") partes.push(renderRegistrarAvulsa());
  let semanas = null;
  if (painel.semanas.length) {
    semanas = renderSemanas();
    partes.push(semanas);
  }
  if (painel.corridas.length) {
    partes.push(renderCorridas());
  } else if (PERFIL === "PROFESSOR") {
    const vazio = document.createElement("p");
    vazio.className = "state-msg";
    vazio.textContent = `${painel.aluno.nome} ainda não registrou nenhuma corrida.`;
    partes.push(vazio);
  }
  conteudo.replaceChildren(...partes);
  if (semanas) desenharPace(semanas);
}

async function carregar() {
  try {
    painel = await api.get(caminho);
    if (PERFIL === "PROFESSOR") {
      $("#contexto").textContent = painel.aluno.nome;
      document.title = `Corrida de ${painel.aluno.nome}`;
    }
    render();
  } catch (e) {
    if (e.status === 404) return showError(conteudo, e.message); // aluno que não é desta professora
    showError(conteudo, "Não foi possível carregar a corrida. Confira a internet e tente de novo.", carregar);
  }
}

// O gráfico do pace depende da largura: redesenha quando ela muda (girar o celular)
let larguraAnterior = innerWidth;
addEventListener("resize", () => {
  if (!painel || innerWidth === larguraAnterior) return;
  larguraAnterior = innerWidth;
  const card = $('[data-role="pace"]')?.closest(".card");
  if (card) desenharPace(card);
});

// Voltou da tela de registrar (ou do plano): confirma o que aconteceu e tira o aviso do endereço,
// pra recarregar a página não repetir
const AVISOS = {
  registrada: "Corrida registrada.", corrigida: "Corrida corrigida.", excluida: "Corrida excluída.",
  plano: "Plano salvo.", encerrado: "Plano encerrado.",
};
function avisarSeVoltouDoRegistro() {
  const parametros = new URLSearchParams(location.search);
  const salvo = parametros.get("salvo");
  if (!AVISOS[salvo]) return;
  toast(AVISOS[salvo]);
  parametros.delete("salvo");
  history.replaceState(null, "", `${location.pathname}${parametros.size ? `?${parametros}` : ""}`);
}

async function iniciar() {
  avisarSeVoltouDoRegistro();
  try {
    await exigirPerfil(PERFIL);
  } catch {
    return showError(conteudo, "Não foi possível carregar a corrida. Confira a internet e tente de novo.", iniciar);
  }
  if (PERFIL === "PROFESSOR") {
    if (!alunoId) return irPara("alunos.html");
    $("#voltar").href = `aluno-ficha.html?id=${alunoId}`;
  }
  carregar();
}

iniciar();
