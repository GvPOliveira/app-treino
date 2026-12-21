// Página: registrar ou corrigir uma corrida (aluno/corrida-registrar.html)
//   ?prevista=ID  registra uma corrida do plano (o tipo já vem marcado e o alvo aparece em cima)
//   ?id=ID        corrige uma corrida feita (e pode excluir); #dia-seguinte rola até a dor do dia seguinte
//   sem nada      registra uma corrida fora do plano
// Dados: GET /aluno/corridas (o plano e as corridas)  ->  POST /aluno/corridas, PUT ou DELETE /aluno/corridas/{id}
//
// O aluno copia a distância e o tempo do relógio ou do Strava; o pace sai da conta, na hora.

import { api, irPara } from "../api.js";
import { exigirPerfil } from "../sessao.js";
import * as fila from "../fila.js";
import { $, $$, fromTemplate, fill, num, parseNum, dataCurta, paramNumero, showError } from "../ui.js";
import { TIPOS_CORRIDA, LOCAIS_CORRIDA, DIAS_DA_SEMANA, lerTempo, comDoisPontos, tempo, pace, textoDaPrevista } from "../corrida.js";

const conteudo = $("#conteudo");
const corridaId = paramNumero("id");
const previstaId = paramNumero("prevista");

let painel = null;
let corrida = null;   // na correção
let prevista = null;  // a corrida do plano que este registro cumpre

const ESFORCOS = ["muito leve", "muito leve", "leve", "leve", "moderado", "moderado", "forte", "forte", "máximo", "máximo"];

// ---------- Formulário ----------

function opcoes(select, itens) {
  select.append(...itens.map(([valor, texto]) => new Option(texto, valor)));
}

function chips(container, nome, itens) {
  for (const [valor, texto] of itens) {
    const input = document.createElement("input");
    Object.assign(input, { className: "sr-only", type: "radio", name: nome, id: `${nome}-${valor}`, value: valor });
    const label = document.createElement("label");
    label.htmlFor = input.id;
    label.textContent = texto;
    container.append(input, label);
  }
}

function montarFormulario() {
  const form = fromTemplate("tpl-form");
  chips($('[data-role="tipos"]', form), "tipo", Object.entries(TIPOS_CORRIDA).map(([k, t]) => [k, t.nome]));
  chips($('[data-role="locais"]', form), "local", Object.entries(LOCAIS_CORRIDA));
  opcoes($("#esforco", form), [["", "Não informar"], ...ESFORCOS.map((nome, i) => [String(i + 1), `${i + 1}, ${nome}`])]);
  opcoes($("#dor-dia-seguinte", form), [["", "Ainda não informei"], ["0", "0, sem dor"],
    ...Array.from({ length: 10 }, (_, i) => [String(i + 1), `${i + 1}/10`])]);
  $("#data", form).max = painel.hoje;
  return form;
}

function preencher() {
  const marcar = (nome, valor) => {
    const caixa = $(`input[name="${nome}"][value="${valor}"]`);
    if (caixa) caixa.checked = true;
  };
  if (corrida) {
    $("#data").value = corrida.data;
    marcar("tipo", corrida.tipo);
    marcar("local", corrida.local);
    $("#distancia").value = num(corrida.distanciaKm);
    $("#tempo").value = tempo(corrida.duracaoSeg);
    $("#esforco").value = corrida.esforco ?? "";
    $("#dor").value = corrida.dorNivel ?? 0;
    for (const caixa of $$('input[name="localDor"]')) caixa.checked = corrida.dorLocais.includes(caixa.value);
    $("#local-outro").value = corrida.dorOutroLocal ?? "";
    $("#dor-dia-seguinte").value = corrida.dorDiaSeguinte ?? "";
    $("#observacao").value = corrida.observacao ?? "";
  } else {
    $("#data").value = painel.hoje;
    marcar("tipo", prevista?.tipo ?? "LEVE");
    marcar("local", "RUA");
  }
  // O alvo do plano aparece como exemplo nos campos (o aluno digita o que fez de verdade)
  if (prevista?.distanciaKm != null) $("#distancia").placeholder = num(prevista.distanciaKm);
  $("#tempo").placeholder = prevista?.duracaoMin != null ? `${prevista.duracaoMin}:00` : "31:10";
}

function mostrarPrevista() {
  if (!prevista) return;
  const caixa = $('[data-role="prevista"]');
  caixa.classList.remove("is-hidden");
  const alvo = textoDaPrevista(prevista);
  // O dia só vem quando a corrida é do plano ativo (na correção, a prevista vem resumida, sem o dia)
  const dia = prevista.diaSemana ? `, ${DIAS_DA_SEMANA[prevista.diaSemana].toLowerCase()}` : "";
  fill(caixa, {
    previstaTitulo: `Plano, semana ${prevista.semana}${dia}: ${TIPOS_CORRIDA[prevista.tipo].nome.toLowerCase()}${alvo ? `, ${alvo}` : ""}`,
    previstaTexto: prevista.descricao ?? "",
  });
}

// ---------- Reações ao que o aluno digita ----------

function atualizarDica() {
  const tipo = $('input[name="tipo"]:checked')?.value;
  $("#dica-tipo").textContent = tipo ? TIPOS_CORRIDA[tipo].dica : "";
}

// "31,10" vira "31:10" enquanto digita (o teclado do iPhone não tem dois pontos)
function trocarPorDoisPontos(input) {
  const novo = comDoisPontos(input.value);
  if (novo === input.value) return;
  const cursor = input.selectionStart;
  input.value = novo;
  input.setSelectionRange(cursor, cursor);
}

function atualizarPace() {
  const distancia = parseNum($("#distancia").value);
  const segundos = lerTempo($("#tempo").value);
  const saida = $("#pace");
  saida.classList.remove("pace-calculado--erro");
  if (!distancia || !segundos) {
    saida.textContent = "";
    return;
  }
  const porKm = segundos / distancia;
  if (porKm < 150 || porKm > 1200) {
    saida.textContent = `Pace de ${pace(porKm)}/km: confira a distância e o tempo.`;
    saida.classList.add("pace-calculado--erro");
  } else {
    saida.textContent = `Pace: ${pace(porKm)}/km`;
  }
}

function atualizarDor() {
  const dor = $("#dor");
  $("#dor-valor").textContent = `${dor.value}/10`;
  $("#locais-dor").classList.toggle("is-hidden", dor.value === "0");
  $("#local-outro").classList.toggle("is-hidden", !$("#local-3").checked);
}

// A dor da manhã seguinte só faz sentido quando a manhã seguinte já chegou
function atualizarDiaSeguinte() {
  const data = $("#data").value;
  $("#dia-seguinte").classList.toggle("is-hidden", !data || data >= painel.hoje);
}

// ---------- Salvar e excluir ----------

function mostrarErro(msg) {
  const erro = $("#erro");
  erro.textContent = msg;
  erro.classList.remove("is-hidden");
}

const mensagemDeErro = (err, padrao) =>
  fila.valeTentarDeNovo(err) ? "Não foi possível falar com o servidor. Confira a internet e tente de novo." : err.message || padrao;

function corpo() {
  const data = $("#data").value;
  if (!data) return "Escolha o dia da corrida.";
  if (data > painel.hoje) return "A data da corrida não pode ser no futuro.";
  const tipo = $('input[name="tipo"]:checked')?.value;
  if (!tipo) return "Escolha o tipo da corrida.";
  const distanciaKm = parseNum($("#distancia").value);
  if (!distanciaKm || distanciaKm <= 0) return "Informe a distância, em km (ex.: 5,2).";
  const duracaoSeg = lerTempo($("#tempo").value);
  if (!duracaoSeg) return "Informe o tempo como o relógio mostra (ex.: 31:10 ou 1:02:05).";
  if ($("#pace").classList.contains("pace-calculado--erro")) {
    return "O pace ficou fora do normal (entre 2:30 e 20:00 por km). Confira a distância e o tempo.";
  }
  const dorNivel = Number($("#dor").value);
  const diaSeguinte = $("#dia-seguinte").classList.contains("is-hidden") ? "" : $("#dor-dia-seguinte").value;
  return {
    previstaId: prevista?.id ?? null,
    data, tipo, distanciaKm, duracaoSeg,
    local: $('input[name="local"]:checked')?.value ?? "RUA",
    esforco: $("#esforco").value ? Number($("#esforco").value) : null,
    dorNivel,
    dorLocais: dorNivel > 0 ? $$('input[name="localDor"]:checked').map((c) => c.value) : [],
    dorOutroLocal: $("#local-outro").value,
    dorDiaSeguinte: diaSeguinte === "" ? null : Number(diaSeguinte),
    observacao: $("#observacao").value,
  };
}

async function salvar(ev) {
  ev.preventDefault();
  const body = corpo();
  if (typeof body === "string") return mostrarErro(body);
  const botao = $("#salvar");
  botao.disabled = true;
  try {
    if (corrida) await api.put(`/aluno/corridas/${corrida.id}`, body);
    else await api.post("/aluno/corridas", body);
    irPara(`corrida.html?salvo=${corrida ? "corrigida" : "registrada"}`);
  } catch (err) {
    mostrarErro(mensagemDeErro(err, "Não foi possível salvar a corrida."));
    botao.disabled = false;
  }
}

async function excluir() {
  if (!confirm(`Excluir a corrida de ${dataCurta(corrida.data)}?`)) return;
  try {
    await api.delete(`/aluno/corridas/${corrida.id}`);
    irPara("corrida.html?salvo=excluida");
  } catch (err) {
    mostrarErro(mensagemDeErro(err, "Não foi possível excluir a corrida."));
  }
}

// ---------- Tela ----------

function render() {
  conteudo.replaceChildren(montarFormulario());
  preencher();
  mostrarPrevista();
  atualizarDica();
  atualizarPace();
  atualizarDor();
  atualizarDiaSeguinte();

  const form = $("#form-corrida");
  form.addEventListener("submit", salvar);
  form.addEventListener("input", (ev) => {
    $("#erro").classList.add("is-hidden");
    if (ev.target.name === "tipo") atualizarDica();
    if (ev.target.id === "tempo") trocarPorDoisPontos(ev.target);
    if (ev.target.id === "distancia" || ev.target.id === "tempo") atualizarPace();
    if (ev.target.id === "dor" || ev.target.name === "localDor") atualizarDor();
    if (ev.target.id === "data") atualizarDiaSeguinte();
  });
  if (corrida) {
    $('[data-role="excluir"]').classList.remove("is-hidden");
    $('[data-acao="excluir"]').addEventListener("click", excluir);
    $("#salvar").textContent = "Salvar correção";
  }
  $("#barra").classList.remove("is-hidden");

  // Veio do "Como ficou no dia seguinte?": vai direto pro campo
  if (location.hash === "#dia-seguinte" && !$("#dia-seguinte").classList.contains("is-hidden")) {
    $("#dia-seguinte").scrollIntoView({ block: "center" });
    $("#dor-dia-seguinte").focus({ preventScroll: true });
  }
}

async function carregar() {
  try {
    painel = await api.get("/aluno/corridas");
  } catch {
    return showError(conteudo, "Não foi possível carregar a corrida. Confira a internet e tente de novo.", carregar);
  }

  if (corridaId) {
    corrida = painel.corridas.find((c) => c.id === corridaId);
    if (!corrida) return showError(conteudo, "Corrida não encontrada. Ela pode ter sido excluída.");
    prevista = corrida.prevista;
    $("#titulo").textContent = "Corrigir corrida";
    $("#contexto").textContent = dataCurta(corrida.data);
    document.title = "Corrigir corrida";
  } else if (previstaId) {
    const semana = painel.plano?.semanas.find((s) => s.corridas.some((c) => c.id === previstaId));
    const doPlano = semana?.corridas.find((c) => c.id === previstaId);
    if (!doPlano) return showError(conteudo, "Essa corrida não está mais no plano. Volte e recarregue a página.");
    // Já foi registrada (outra aba, ou o botão voltar): abre a correção dela
    if (doPlano.feita) return irPara(`corrida-registrar.html?id=${doPlano.feita.id}`);
    prevista = { ...doPlano, semana: semana.numero };
    $("#contexto").textContent = `Plano, semana ${semana.numero}`;
  } else {
    $("#contexto").textContent = painel.plano ? "Fora do plano" : "Nova corrida";
  }
  render();
}

async function iniciar() {
  try {
    await exigirPerfil("ALUNO");
  } catch {
    return showError(conteudo, "Não foi possível carregar a corrida. Confira a internet e tente de novo.", iniciar);
  }
  carregar();
}

iniciar();
