// Página: a evolução de um exercício (aluno/evolucao-exercicio.html?id=EX e
// professora/evolucao-exercicio.html?aluno=ID&id=EX), aberta pela lista da visão geral.
// Dados: GET /aluno/estatisticas/exercicios/{id} ou GET /professor/alunos/{id}/estatisticas/exercicios/{ex},
//        com ?periodo=. É o mesmo item da lista da visão geral, com as mesmas regras.
//
// A mesma tela serve aos dois perfis: o <body data-perfil="..."> diz quem é.

import { api, irPara } from "../api.js";
import { exigirPerfil } from "../sessao.js";
import { $, num, parseDate, paramNumero, contar, showError, showLoading } from "../ui.js";
import { progressao } from "../graficos.js";
import {
  PERFIL, alunoId, el, card, diaMes, serie, quantidade, comSinal, selo, mudanca, SITUACOES,
  periodoDoEndereco, abasDePeriodo, enderecoDaEvolucao,
} from "../evolucao.js";

const exercicioId = paramNumero("id");
const caminho = PERFIL === "PROFESSOR"
  ? `/professor/alunos/${alunoId}/estatisticas/exercicios/${exercicioId}`
  : `/aluno/estatisticas/exercicios/${exercicioId}`;
const conteudo = $("#conteudo");

let periodo = periodoDoEndereco();
let dados = null;

function renderResumo(e) {
  const bloco = (rotulo, valor, detalhe) => el("div", { class: "painel__item" },
    el("p", { class: "stat__label" }, rotulo),
    el("p", { class: "stat__value" }, valor),
    detalhe ? el("p", { class: "painel__detalhe" }, detalhe) : null);
  const ultimo = e.pontos.at(-1);
  const itens = [
    bloco("Recorde", serie(e.semCarga, e.recorde.carga, e.recorde.reps, e.porTempo),
      `em ${diaMes(e.recorde.data)}${e.cargaPorHalter ? ", por halter" : ""}`),
    bloco("Último treino", serie(e.semCarga, ultimo.carga, ultimo.reps, e.porTempo), `em ${diaMes(ultimo.data)}`),
    bloco("Treinos", String(e.pontos.length), "no período"),
  ];
  if (e.variacao != null) {
    // Variação zero escrita "0 kg" pareceria carga zero
    const unidade = !e.semCarga ? "kg" : e.porTempo ? "s" : "reps";
    const valor = e.variacao === 0 ? "igual" : `${comSinal(e.variacao)} ${unidade}`;
    itens.push(bloco(!e.semCarga ? "Carga" : e.porTempo ? "Tempo" : "Repetições", valor, "do primeiro ao último treino"));
  }

  const textos = [];
  // Só quando mudou: "No período: 20 kg × 12" repetiria o último treino
  if (e.pontos.length > 1 && mudanca(e).includes("→")) textos.push(`No período: ${mudanca(e)}.`);
  if (e.repsMin && e.repsMax) {
    const unidade = e.porTempo ? "s" : "repetições";
    textos.push(e.repsMin === e.repsMax ? `Previsto: ${e.repsMax} ${unidade}.` : `Faixa prevista: ${e.repsMin} a ${e.repsMax} ${unidade}.`);
  }
  // Parado: o selo diz "sem progresso", e a frase ao lado diz desde quando
  const parado = e.situacao === "SEM_PROGRESSO"
    ? el("span", { class: "exercicio__parado" },
      `${e.treinosSemPassar} treinos seguidos sem passar de ${serie(e.semCarga, e.recorde.carga, e.recorde.reps, e.porTempo)}`)
    : null;

  return el("section", { class: "card" },
    el("div", { class: "exercicio__situacao" }, selo(e.situacao), parado),
    el("div", { class: "painel" }, itens),
    textos.map((t) => el("p", { class: "exercicio__texto" }, t)));
}

// "Carga e repetições", "Carga e tempo", "Repetições" ou "Tempo"
const tituloDoGrafico = (e) => {
  const quanto = e.porTempo ? "tempo" : "repetições";
  return e.semCarga ? quanto[0].toUpperCase() + quanto.slice(1) : `Carga e ${quanto}`;
};

function renderGrafico(e) {
  if (e.pontos.length < 2) {
    return card(tituloDoGrafico(e), el("p", { class: "list-item__meta" }, "Só um treino no período: o gráfico aparece a partir do segundo."));
  }
  const grafico = el("div", { class: "exercicio__grafico" });
  const legenda = el("p", { class: "grafico-legenda", "aria-hidden": "true" },
    el("span", { class: "grafico-legenda__ponto" }, "melhor série do treino"),
    e.semCarga ? null : el("span", { class: "grafico-legenda__recorde" }, "recorde"),
    e.repsMin ? el("span", { class: "grafico-legenda__faixa" }, e.porTempo ? "faixa de tempo" : "faixa de repetições") : null);
  const recorde = indiceDoRecorde(e);
  // Desenha depois de entrar na página, quando já tem largura
  requestAnimationFrame(() => progressao(grafico, e.pontos.map((p, i) => ({
    data: parseDate(p.data),
    carga: p.carga,
    reps: p.reps,
    recorde: i === recorde,
    dica: `${diaMes(p.data)}: ${serie(e.semCarga, p.carga, p.reps, e.porTempo)}${i === recorde ? " (recorde)" : ""}`,
  })), {
    semCarga: e.semCarga,
    porTempo: e.porTempo,
    repsMin: e.repsMin,
    repsMax: e.repsMax,
    alturaCarga: 150,
    alturaReps: e.semCarga ? 160 : 96,
    rotulo: `${e.nome}: melhor série de cada treino, ${mudanca(e)}. ${SITUACOES[e.situacao].nome}.`,
  }));
  return card(tituloDoGrafico(e),
    el("p", { class: "list-item__meta" }, "A melhor série de cada treino. Toque no gráfico para ver o treino."),
    grafico, legenda);
}

// O recorde é de todos os tempos: só aparece no gráfico se foi num treino do período
function indiceDoRecorde(e) {
  return e.pontos.findLastIndex((p) => p.data === e.recorde.data && p.carga === e.recorde.carga && p.reps === e.recorde.reps);
}

// Todos os treinos, do mais novo pro mais antigo: o mesmo dado do gráfico, em texto
function renderTreinos(e) {
  const recorde = indiceDoRecorde(e);
  const linhas = e.pontos.map((p, i) => el("tr", {},
    el("td", {}, diaMes(p.data)),
    el("td", {}, p.series.map((s) => (e.semCarga ? quantidade(e.porTempo, s.reps) : `${num(s.carga)} × ${quantidade(e.porTempo, s.reps)}`)).join(", "),
      i === recorde ? el("span", { class: "badge badge--neutral tabela__marca" }, "recorde") : null))).reverse();
  return card("Treinos",
    el("p", { class: "list-item__meta" }, `${contar(e.pontos.length, "treino", "treinos")} no período, com todas as séries de trabalho.`),
    el("table", { class: "tabela" },
      el("thead", {}, el("tr", {}, el("th", {}, "Data"), el("th", {}, !e.semCarga ? "Séries de trabalho" : e.porTempo ? "Tempo" : "Repetições"))),
      el("tbody", {}, linhas)));
}

function montar() {
  const e = dados.exercicio;
  const de = PERFIL === "PROFESSOR" ? ` (${dados.aluno.nome})` : "";
  $("#titulo").textContent = e.nome;
  document.title = `${e.nome}${de}`;
  $("#contexto").textContent = [e.treino?.nome, `${diaMes(dados.inicio)} a ${diaMes(dados.fim)}`].filter(Boolean).join(" · ");
  conteudo.replaceChildren(renderResumo(e), renderGrafico(e), renderTreinos(e));
}

async function carregar() {
  showLoading(conteudo);
  $("#voltar").href = enderecoDaEvolucao(periodo);
  try {
    dados = await api.get(`${caminho}?periodo=${periodo}`);
    montar();
  } catch (e) {
    dados = null;
    // Ex.: o exercício não foi feito no período escolhido. As abas continuam valendo.
    if (e.status === 404) return showError(conteudo, e.message);
    showError(conteudo, "Não foi possível carregar o exercício. Confira a internet e tente de novo.", carregar);
  }
}

// Girar o celular muda a largura: redesenha o gráfico, sem buscar de novo.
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
  if (PERFIL === "PROFESSOR" && !alunoId) return irPara("alunos.html");
  if (!exercicioId) return irPara(enderecoDaEvolucao(periodo));
  abasDePeriodo(periodo, (novo) => {
    periodo = novo;
    carregar();
  });
  carregar();
}

iniciar();
