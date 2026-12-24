// Página: um treino do histórico (aluno/sessao.html?id=SESSAO_ID)
// Dados: GET /aluno/sessoes/{id}  ->  PUT /aluno/sessoes/{id} (corrigir) ou DELETE (excluir)
//
// A correção manda o treino inteiro: as séries que ficaram (com a carga, as repetições e o que
// sobrou), os cardios, o "como foi" e a dor. Série removida é a que não vai no PUT.
// As séries do treino que ficaram sem marcar (finalizou antes da hora) aparecem apagadas; as que o
// aluno acrescentar vão em "novas".

import { api, irPara } from "../api.js";
import { exigirPerfil } from "../sessao.js";
import * as fila from "../fila.js";
import { $, $$, fromTemplate, fill, icon, num, parseNum, dataCurta, quandoComHora, cargaMuitoDiferente, toast, showError, CARDIOS, textoDoCardio } from "../ui.js";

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

// Série feita (s.id) ou que ficou sem marcar (nova: s.seriePrevistaId, sem carga nem repetições)
function renderSerie(ex, s, nova = false) {
  const li = fromTemplate("tpl-serie");
  li.classList.add(s.tipo === "AQUECIMENTO" ? "set-row--warmup" : "set-row--work");
  if (nova) li.dataset.seriePrevistaId = s.seriePrevistaId;
  else li.dataset.serieId = s.id;
  const unidadeDaCarga = ex.cargaPorHalter ? "kg/halter" : "kg";
  const faixaPrevista = faixa(s.previstoRepsMin, s.previstoRepsMax);
  let previsto;
  let unidade;
  if (ex.porTempo) {
    // "30–45 s" e, com carga, "× 10 kg"
    previsto = `${faixaPrevista} s`;
    unidade = s.previstoCarga != null ? `× ${num(s.previstoCarga)} ${unidadeDaCarga}` : "";
  } else {
    previsto = s.previstoCarga != null ? `${faixaPrevista} × ${num(s.previstoCarga)}` : faixaPrevista;
    unidade = s.previstoCarga != null ? unidadeDaCarga : "reps";
  }
  fill(li, {
    ordem: s.ordem,
    tipo: s.tipo === "AQUECIMENTO" ? "Aquec." : "Trab.",
    previsto,
    unidade,
    cargaLabel: ex.cargaPorHalter ? "Kg por halter" : "Kg",
  });
  ligarLabels(li, "serie");
  const carga = li.querySelector('[data-input="carga"]');
  const reps = li.querySelector('[data-input="reps"]');
  if (ex.porTempo) {
    li.querySelector('[data-for="reps"]').textContent = "Seg";
    reps.max = "600";
  }
  if (nova) {
    reps.placeholder = faixaPrevista;
  } else {
    carga.value = num(s.carga);
    reps.value = s.reps;
  }
  // A sobra é contada em repetições: num exercício por tempo, não tem
  if (ex.porTempo || (s.previstoSobraAlvo == null && s.sobra == null)) {
    li.querySelector('[data-role="sobra"]').remove();
    li.querySelector(".set-row__inputs").classList.add("set-row__inputs--two");
  } else if (s.sobra != null) {
    li.querySelector('[data-input="sobra"]').value = s.sobra;
  } else if (nova) {
    li.querySelector('[data-input="sobra"]').placeholder = s.previstoSobraAlvo;
  }
  marcarFora(li, nova); // a que ficou sem marcar começa fora do treino
  return li;
}

const ehNova = (li) => "seriePrevistaId" in li.dataset;
const estaFora = (li) => li.classList.contains(ehNova(li) ? "is-nao-feita" : "is-removida");

// Tocar no X tira a série do treino; no + de uma série que ficou sem marcar, acrescenta. Tocar de
// novo desfaz: até salvar, nada muda.
function marcarFora(li, fora) {
  const nova = ehNova(li);
  li.classList.toggle(nova ? "is-nao-feita" : "is-removida", fora);
  const aviso = li.querySelector('[data-role="removida"]');
  aviso.textContent = nova ? (fora ? "Não marcada. Se fez, toque no +" : "Vai entrar no treino") : "Vai sair do treino";
  aviso.classList.toggle("is-hidden", !nova && !fora);
  for (const input of li.querySelectorAll("input")) input.disabled = fora;
  const botao = li.querySelector('[data-acao="remover-serie"]');
  botao.replaceChildren(icon(fora ? "plus" : "close"));
  const n = li.querySelector('[data-field="ordem"]').textContent;
  botao.setAttribute("aria-label", nova
    ? (fora ? `Acrescentar a série ${n}` : `Não acrescentar a série ${n}`)
    : (fora ? `Manter a série ${n}` : `Remover a série ${n}`));
}

function renderExercicio(ex) {
  const card = fromTemplate("tpl-exercicio");
  fill(card, { nome: ex.nome });
  card.querySelector(".set-list").append(
    ...[...ex.series.map((s) => renderSerie(ex, s)), ...(ex.naoFeitas ?? []).map((s) => renderSerie(ex, s, true))]
      .sort((a, b) => Number(a.querySelector('[data-field="ordem"]').textContent)
        - Number(b.querySelector('[data-field="ordem"]').textContent)));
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
  // O cardio que a professora montou: "Adicionar" já vem com o tipo e os valores dele
  const previstos = sessao.cardiosPrevistos ?? [];
  const linhaPrevisto = $('[data-role="cardio-previsto"]');
  linhaPrevisto.textContent = `Previsto: ${previstos.map(textoDoCardio).join("; ")}.`;
  linhaPrevisto.classList.toggle("is-hidden", !previstos.length);
  const sugerido = previstos.find((c) => !sessao.cardios.some((feito) => feito.tipo === c.tipo));
  if (sugerido) select.value = sugerido.tipo;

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
      const entrando = ehNova(li) && estaFora(li);
      marcarFora(li, !estaFora(li));
      if (entrando) preencherComOPrevisto(li);
    } else if (acao === "remover-cardio") {
      botao.closest(".cardio").remove();
      atualizarSemCardio();
    } else if (acao === "adicionar-cardio") {
      const tipo = $("#novo-cardio").value;
      const previsto = (sessao.cardiosPrevistos ?? []).find((c) => c.tipo === tipo);
      const novo = renderCardio({ ...previsto, tipo });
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

// Série acrescentada: a carga já vem com a prevista (a mais comum), e o cursor vai pras repetições.
// Num exercício por tempo sem carga prevista (prancha), a carga é 0.
function preencherComOPrevisto(li) {
  const { ex, s } = naoFeitas().get(Number(li.dataset.seriePrevistaId)) ?? {};
  const carga = li.querySelector('[data-input="carga"]');
  const sugerida = s?.previstoCarga ?? (ex?.porTempo ? 0 : null);
  if (sugerida != null && carga.value === "") carga.value = num(sugerida);
  li.querySelector('[data-input="reps"]').focus();
}

// "?? []": sem internet (ou com o servidor acordando), a página pode receber a resposta guardada no
// celular antes da versão que trouxe as séries não feitas. Aí só não aparece o que completar.
const naoFeitas = () => new Map(sessao.exercicios.flatMap((ex) => (ex.naoFeitas ?? []).map((s) => [s.seriePrevistaId, { ex, s }])));

function mostrarErro(msg) {
  erro.textContent = msg;
  erro.classList.remove("is-hidden");
}

const mensagemDeErro = (err, padrao) =>
  fila.valeTentarDeNovo(err) ? "Não foi possível falar com o servidor. Confira a internet e tente de novo." : err.message || padrao;

// ---------- Salvar ----------

function lerSeries() {
  const originais = new Map(sessao.exercicios.flatMap((ex) => ex.series.map((s) => [s.id, { ex, s }])));
  const previstas = naoFeitas();
  const series = [];
  const novas = [];
  const avisos = new Map(); // um aviso por exercício
  for (const li of $$(".set-row")) {
    if (estaFora(li)) continue;
    const nova = ehNova(li);
    const { ex, s } = nova ? previstas.get(Number(li.dataset.seriePrevistaId)) : originais.get(Number(li.dataset.serieId));
    const carga = parseNum(li.querySelector('[data-input="carga"]').value);
    const reps = parseNum(li.querySelector('[data-input="reps"]').value);
    const sobraInput = li.querySelector('[data-input="sobra"]');
    const sobra = sobraInput ? parseNum(sobraInput.value) : null;
    if (carga == null || reps == null) return { erro: "Preencha a carga e as repetições de todas as séries, ou tire a série." };
    const valores = { carga, reps: Math.trunc(reps), sobra: sobra == null ? null : Math.trunc(sobra) };
    if (nova) novas.push({ seriePrevistaId: s.seriePrevistaId, ...valores });
    else series.push({ id: s.id, ...valores });
    // Só confere a carga que mudou (ou que entrou), numa série com carga prevista (a que muda o treino;
    // no aquecimento também, que acompanha a carga como as séries de trabalho)
    if ((nova || carga !== s.carga) && cargaMuitoDiferente(carga, s.previstoCarga) && !avisos.has(ex.nome)) {
      const halter = ex.cargaPorHalter ? " por halter" : "";
      avisos.set(ex.nome, `• ${ex.nome}: ${num(carga)} kg${halter} (previsto: ${num(s.previstoCarga)} kg)`);
    }
  }
  return { series, novas, avisos: [...avisos.values()] };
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
  if (!lidas.series.length && !lidas.novas.length && !cardios.length) {
    return mostrarErro("O treino ficou vazio. Pra apagar tudo, use Excluir este treino.");
  }
  if (lidas.avisos.length && !confirm(`Confira a carga antes de salvar:\n\n${lidas.avisos.join("\n")}\n\n`
      + "Se este é o seu último treino, essa carga vira a carga prevista do próximo. Está certo?")) {
    return mostrarErro("Corrija a carga e toque em Salvar correção de novo.");
  }

  const nivel = Number($("#dor").value);
  const body = {
    series: lidas.series,
    novas: lidas.novas,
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
