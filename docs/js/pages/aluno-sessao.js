// Página: um treino do histórico (aluno/sessao.html?id=SESSAO_ID)
// Dados: GET /aluno/sessoes/{id}  ->  PUT /aluno/sessoes/{id} (corrigir) ou DELETE (excluir)
//
// A correção manda o treino inteiro: as séries que ficaram (com a carga, as repetições e o que
// sobrou), os cardios, o "como foi" e a dor. Série removida é a que não vai no PUT.

import { api, irPara } from "../api.js";
import { exigirPerfil } from "../sessao.js";
import * as fila from "../fila.js";
import { $, $$, fromTemplate, fill, icon, num, parseNum, dataCurta, quandoComHora, cargaMuitoDiferente, toast, showError, CARDIOS } from "../ui.js";

const sessaoId = Number(new URLSearchParams(location.search).get("id"));
const conteudo = $("#conteudo");
const barra = $("#barra");
const erro = $("#erro");
const botaoSalvar = $("#salvar");

const CAMPOS_CARDIO = ["minutos", "velocidadeKmh", "inclinacao", "nivel", "distanciaKm"];

let sessao = null;        // o treino como veio da API
let dorAlterada = false;  // sem dor informada no registro, só manda a dor se o aluno mexer nela
let uid = 0;
const nextUid = (prefixo) => `${prefixo}-${++uid}`;

// ---------- Séries ----------

const faixa = (min, max) => (min === max ? `${min}` : `${min}–${max}`);

// Liga cada <label data-for="x"> ao input data-input="x" do mesmo bloco
function ligarLabels(bloco, prefixo) {
  for (const input of bloco.querySelectorAll("[data-input]")) {
    input.id = nextUid(prefixo);
    const label = bloco.querySelector(`[data-for="${input.dataset.input}"]`);
    if (label) label.htmlFor = input.id;
  }
}

function renderSerie(ex, s) {
  const li = fromTemplate("tpl-serie");
  li.classList.add(s.tipo === "AQUECIMENTO" ? "set-row--warmup" : "set-row--work");
  li.dataset.serieId = s.id;
  const previsto = s.previstoCarga != null
    ? `${faixa(s.previstoRepsMin, s.previstoRepsMax)} × ${num(s.previstoCarga)}`
    : faixa(s.previstoRepsMin, s.previstoRepsMax);
  fill(li, {
    ordem: s.ordem,
    tipo: s.tipo === "AQUECIMENTO" ? "Aquec." : "Trab.",
    previsto,
    unidade: s.previstoCarga != null ? (ex.cargaPorHalter ? "kg/halter" : "kg") : "reps",
    cargaLabel: ex.cargaPorHalter ? "Kg por halter" : "Kg",
  });
  ligarLabels(li, "serie");
  li.querySelector('[data-input="carga"]').value = num(s.carga);
  li.querySelector('[data-input="reps"]').value = s.reps;
  if (s.previstoSobraAlvo == null && s.sobra == null) {
    li.querySelector('[data-role="sobra"]').remove();
    li.querySelector(".set-row__inputs").classList.add("set-row__inputs--two");
  } else if (s.sobra != null) {
    li.querySelector('[data-input="sobra"]').value = s.sobra;
  }
  marcarRemovida(li, false);
  return li;
}

// Tocar no X tira a série do treino; tocar de novo traz de volta (até salvar, nada muda)
function marcarRemovida(li, removida) {
  li.classList.toggle("is-removida", removida);
  li.querySelector('[data-role="removida"]').classList.toggle("is-hidden", !removida);
  for (const input of li.querySelectorAll("input")) input.disabled = removida;
  const botao = li.querySelector('[data-acao="remover-serie"]');
  botao.replaceChildren(icon(removida ? "plus" : "close"));
  botao.setAttribute("aria-label", removida ? `Manter a série ${li.querySelector('[data-field="ordem"]').textContent}`
    : `Remover a série ${li.querySelector('[data-field="ordem"]').textContent}`);
}

function renderExercicio(ex) {
  const card = fromTemplate("tpl-exercicio");
  fill(card, { nome: ex.nome });
  card.querySelector(".set-list").append(...ex.series.map((s) => renderSerie(ex, s)));
  return card;
}

// ---------- Cardio ----------

function renderCardio(c) {
  const bloco = fromTemplate("tpl-cardio");
  bloco.dataset.tipo = c.tipo;
  const nome = CARDIOS[c.tipo]?.nome ?? "Cardio";
  fill(bloco, { nome });
  bloco.querySelector('[data-acao="remover-cardio"]').setAttribute("aria-label", `Remover ${nome.toLowerCase()}`);
  const campos = CARDIOS[c.tipo]?.campos ?? [];
  for (const campo of bloco.querySelectorAll("[data-so]")) {
    campo.classList.toggle("is-hidden", !campos.includes(campo.dataset.so) && c[campo.dataset.so] == null);
  }
  ligarLabels(bloco, "cardio");
  for (const campo of CAMPOS_CARDIO) {
    if (c[campo] != null) bloco.querySelector(`[data-input="${campo}"]`).value = num(c[campo]);
  }
  return bloco;
}

function atualizarSemCardio() {
  $('[data-role="sem-cardio"]').classList.toggle("is-hidden", $("#cardios").children.length > 0);
}

// ---------- Dor ----------

function atualizarDor() {
  const dor = $("#dor");
  $("#dor-valor").textContent = `${dor.value}/10`;
  $("#locais-dor").classList.toggle("is-hidden", dor.value === "0");
}

function preencherComoFoi() {
  $("#como-foi").value = sessao.observacao ?? "";
  const dor = sessao.dor;
  $("#dor").value = dor?.nivel ?? 0;
  for (const caixa of $$('input[name="localDor"]')) caixa.checked = !!dor?.locais.includes(caixa.value);
  $("#local-outro").value = dor?.outroLocal ?? "";
  dorAlterada = false;
  atualizarDor();
}

// ---------- Tela ----------

function render() {
  $("#contexto").textContent = `${dataCurta(sessao.data)} · registrado ${quandoComHora(sessao.registradaEm).toLowerCase()}`;
  $("#titulo").textContent = sessao.treino;
  document.title = `${sessao.treino} (${dataCurta(sessao.data)})`;

  const form = fromTemplate("tpl-form");
  conteudo.replaceChildren(form);
  $("#exercicios").append(...sessao.exercicios.map(renderExercicio));
  $("#cardios").append(...sessao.cardios.map(renderCardio));
  atualizarSemCardio();

  const select = $("#novo-cardio");
  select.append(...Object.entries(CARDIOS).map(([tipo, { nome }]) => new Option(nome, tipo)));

  preencherComoFoi();
  ligarEventos(form);
  barra.classList.remove("is-hidden");
  erro.classList.add("is-hidden");
}

function ligarEventos(form) {
  form.addEventListener("click", (ev) => {
    const botao = ev.target.closest("[data-acao]");
    if (!botao) return;
    const acao = botao.dataset.acao;
    if (acao === "remover-serie") {
      const li = botao.closest(".set-row");
      marcarRemovida(li, !li.classList.contains("is-removida"));
    } else if (acao === "remover-cardio") {
      botao.closest(".cardio").remove();
      atualizarSemCardio();
    } else if (acao === "adicionar-cardio") {
      const novo = renderCardio({ tipo: $("#novo-cardio").value });
      $("#cardios").append(novo);
      atualizarSemCardio();
      novo.querySelector('[data-input="minutos"]').focus();
    } else if (acao === "excluir") {
      excluir();
    }
  });
  form.addEventListener("input", (ev) => {
    if (ev.target.closest("#dor") || ev.target.closest("#locais-dor")) {
      dorAlterada = true;
      atualizarDor();
    }
    erro.classList.add("is-hidden");
  });
  form.addEventListener("submit", salvar);
}

function mostrarErro(msg) {
  erro.textContent = msg;
  erro.classList.remove("is-hidden");
}

const mensagemDeErro = (err, padrao) =>
  fila.valeTentarDeNovo(err) ? "Não foi possível falar com o servidor. Confira a internet e tente de novo." : err.message || padrao;

// ---------- Salvar ----------

function lerSeries() {
  const originais = new Map(sessao.exercicios.flatMap((ex) => ex.series.map((s) => [s.id, { ex, s }])));
  const series = [];
  const avisos = new Map(); // um aviso por exercício
  for (const li of $$(".set-row:not(.is-removida)")) {
    const { ex, s } = originais.get(Number(li.dataset.serieId));
    const carga = parseNum(li.querySelector('[data-input="carga"]').value);
    const reps = parseNum(li.querySelector('[data-input="reps"]').value);
    const sobraInput = li.querySelector('[data-input="sobra"]');
    const sobra = sobraInput ? parseNum(sobraInput.value) : null;
    if (carga == null || reps == null) return { erro: "Preencha a carga e as repetições de todas as séries, ou remova a série." };
    series.push({ id: s.id, carga, reps: Math.trunc(reps), sobra: sobra == null ? null : Math.trunc(sobra) });
    // Só confere a carga que mudou, numa série de trabalho com carga prevista (a que muda o treino)
    if (carga !== s.carga && s.tipo === "TRABALHO" && cargaMuitoDiferente(carga, s.previstoCarga) && !avisos.has(ex.nome)) {
      const halter = ex.cargaPorHalter ? " por halter" : "";
      avisos.set(ex.nome, `• ${ex.nome}: ${num(carga)} kg${halter} (previsto: ${num(s.previstoCarga)} kg)`);
    }
  }
  return { series, avisos: [...avisos.values()] };
}

function lerCardios() {
  const cardios = [];
  for (const bloco of $$("#cardios .cardio")) {
    const cardio = { tipo: bloco.dataset.tipo };
    for (const campo of CAMPOS_CARDIO) {
      const input = bloco.querySelector(`[data-input="${campo}"]`);
      const valor = input.closest(".is-hidden") ? null : parseNum(input.value);
      cardio[campo] = valor != null && (campo === "minutos" || campo === "nivel") ? Math.trunc(valor) : valor;
    }
    if (!cardio.minutos) return { erro: "No cardio, informe o tempo." };
    cardios.push(cardio);
  }
  return { cardios };
}

async function salvar(ev) {
  ev.preventDefault();
  const lidas = lerSeries();
  if (lidas.erro) return mostrarErro(lidas.erro);
  const { cardios, erro: erroCardio } = lerCardios();
  if (erroCardio) return mostrarErro(erroCardio);
  if (!lidas.series.length && !cardios.length) {
    return mostrarErro("O treino ficou vazio. Pra apagar tudo, use Excluir este treino.");
  }
  if (lidas.avisos.length && !confirm(`Confira a carga antes de salvar:\n\n${lidas.avisos.join("\n")}\n\n`
      + "Se este é o seu último treino, essa carga vira a carga prevista do próximo. Está certo?")) {
    return mostrarErro("Corrija a carga e toque em Salvar correção de novo.");
  }

  const nivel = Number($("#dor").value);
  const body = {
    series: lidas.series,
    cardios,
    observacao: $("#como-foi").value.trim(),
    // Sem dor no registro e sem mexer agora: não manda, e continua "não informado"
    dor: sessao.dor || dorAlterada ? {
      nivel,
      locais: nivel > 0 ? $$('input[name="localDor"]:checked').map((c) => c.value) : [],
      outroLocal: nivel > 0 ? $("#local-outro").value.trim() : "",
    } : null,
  };

  botaoSalvar.disabled = true;
  botaoSalvar.textContent = "Salvando…";
  try {
    await api.put(`/aluno/sessoes/${sessaoId}`, body);
    sessao = await api.get(`/aluno/sessoes/${sessaoId}`);
    render();
    toast("Treino corrigido.");
  } catch (err) {
    mostrarErro(mensagemDeErro(err, "Não foi possível salvar a correção."));
  } finally {
    botaoSalvar.disabled = false;
    botaoSalvar.textContent = "Salvar correção";
  }
}

async function excluir() {
  if (!confirm(`Excluir o treino de ${dataCurta(sessao.data)}?\n\nIsso não dá pra desfazer.`)) return;
  try {
    await api.delete(`/aluno/sessoes/${sessaoId}`);
    irPara(`historico.html?excluido=1`);
  } catch (err) {
    mostrarErro(mensagemDeErro(err, "Não foi possível excluir o treino."));
  }
}

// ---------- Início ----------

async function carregar() {
  try {
    await exigirPerfil("ALUNO");
    if (!sessaoId) throw Object.assign(new Error("Treino não encontrado no seu histórico."), { status: 404 });
    sessao = await api.get(`/aluno/sessoes/${sessaoId}`);
    render();
  } catch (err) {
    $("#titulo").textContent = "Treino";
    if (err.status === 404) {
      showError(conteudo, err.message);
      return;
    }
    showError(conteudo, "Não foi possível carregar o treino. Confira a internet e tente de novo.", carregar);
  }
}

carregar();
