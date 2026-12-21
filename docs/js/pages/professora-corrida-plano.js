// Página: montar ou editar o plano de corrida de um aluno (professora/corrida-plano.html?aluno=ID)
// Dados: GET /professor/alunos/{id}/corridas (o plano ativo vem em "plano")
//        -> PUT /professor/alunos/{id}/plano-corrida (cria ou edita) e DELETE (encerra)
//
// O plano é uma lista de semanas, e cada semana uma lista de corridas. A tela guarda tudo num
// modelo em memória (os campos como texto, do jeito que foram digitados) e só converte na hora
// de salvar. Corrida que já existia leva o id: assim o backend mantém o "feita" do aluno.
// O dia de cada corrida é opcional; ao salvar, o backend põe as corridas da semana na ordem dos dias.

import { api, irPara } from "../api.js";
import { exigirPerfil } from "../sessao.js";
import * as fila from "../fila.js";
import { $, fromTemplate, fill, num, parseNum, parseDate, isoLocal, paramNumero, showError } from "../ui.js";
import { TIPOS_CORRIDA, DIAS_DA_SEMANA, MODELO_VOLTA_10KM, lerPace, pace, textoDaPrevista, comDoisPontos } from "../corrida.js";

const conteudo = $("#conteudo");
const alunoId = paramNumero("aluno");

let existe = false;     // o aluno já tem plano ativo (salvar edita; dá pra encerrar)
let plano = null;       // { nome, objetivo, dataInicio, semanas: [[corrida]] }
let alterado = false;   // pra avisar antes de sair sem salvar

const diaMes = (d) => `${String(d.getDate()).padStart(2, "0")}/${String(d.getMonth() + 1).padStart(2, "0")}`;

function segundaDaSemana(iso) {
  const d = parseDate(iso);
  d.setDate(d.getDate() - ((d.getDay() + 6) % 7));
  return d;
}

// Plano novo começa nesta semana até quarta; de quinta em diante, na próxima segunda
function inicioPadrao() {
  const hoje = new Date();
  const segunda = segundaDaSemana(isoLocal(hoje));
  if ((hoje.getDay() + 6) % 7 >= 3) segunda.setDate(segunda.getDate() + 7);
  return isoLocal(segunda);
}

// ---------- Modelo da tela ----------

// Da API (ou do modelo de mercado) pro formato da tela: números viram texto pros campos
const paraTela = (c) => ({
  id: c.id ?? null,
  dia: c.diaSemana ?? "",
  tipo: c.tipo,
  duracao: c.duracaoMin == null ? "" : String(c.duracaoMin),
  distancia: c.distanciaKm == null ? "" : num(c.distanciaKm),
  paceDe: c.paceDeSeg == null ? "" : pace(c.paceDeSeg),
  paceAte: c.paceAteSeg == null ? "" : pace(c.paceAteSeg),
  descricao: c.descricao ?? "",
  aberta: false,
});

const corridaNova = () => ({ id: null, dia: "", tipo: "LEVE", duracao: "", distancia: "", paceDe: "", paceAte: "", descricao: "", aberta: true });

// O texto do resumo usa os campos como estão agora (o que não der pra ler fica de fora)
function resumoDe(c) {
  const alvo = textoDaPrevista({
    duracaoMin: parseNum(c.duracao),
    distanciaKm: parseNum(c.distancia),
    paceDeSeg: lerPace(c.paceDe),
    paceAteSeg: lerPace(c.paceAte),
  });
  return [DIAS_DA_SEMANA[c.dia], TIPOS_CORRIDA[c.tipo].nome, alvo].filter(Boolean).join(" · ");
}

// ---------- Semanas ----------

function renderSemanas() {
  const lista = $("#semanas");
  const inicio = plano.dataInicio ? segundaDaSemana(plano.dataInicio) : null;
  lista.replaceChildren(...plano.semanas.map((corridas, i) => {
    const card = fromTemplate("tpl-semana");
    let datas = "";
    if (inicio) {
      const de = new Date(inicio);
      de.setDate(de.getDate() + i * 7);
      const ate = new Date(de);
      ate.setDate(ate.getDate() + 6);
      datas = `${diaMes(de)} a ${diaMes(ate)}`;
    }
    fill(card, { titulo: `Semana ${i + 1}`, datas });
    card.querySelector('[data-role="corridas"]').append(...corridas.map((c, j) => renderCorrida(c, i, j)));
    card.querySelector('[data-role="vazia"]').classList.toggle("is-hidden", corridas.length > 0);
    card.querySelector('[data-acao="adicionar-corrida"]').addEventListener("click", () => {
      corridas.push(corridaNova());
      mudou();
      renderSemanas();
    });
    card.querySelector('[data-acao="duplicar"]').addEventListener("click", () => {
      // A cópia é de corridas novas (sem id): as feitas continuam ligadas à semana original
      plano.semanas.splice(i + 1, 0, corridas.map((c) => ({ ...c, id: null, aberta: false })));
      mudou();
      renderSemanas();
    });
    const remover = card.querySelector('[data-acao="remover-semana"]');
    remover.disabled = plano.semanas.length === 1;
    remover.addEventListener("click", () => {
      if (corridas.length && !confirm(`Remover a semana ${i + 1} e as corridas dela?`)) return;
      plano.semanas.splice(i, 1);
      mudou();
      renderSemanas();
    });
    return card;
  }));
}

function renderCorrida(c, semana, posicao) {
  const li = fromTemplate("tpl-corrida");
  const detalhes = li.querySelector("details");
  detalhes.open = c.aberta;
  detalhes.addEventListener("toggle", () => { c.aberta = detalhes.open; });

  const select = li.querySelector('[data-campo="tipo"]');
  select.append(...Object.entries(TIPOS_CORRIDA).map(([k, t]) => new Option(t.nome, k, false, k === c.tipo)));
  li.querySelector('[data-campo="dia"]').append(new Option("Sem dia", ""),
    ...Object.entries(DIAS_DA_SEMANA).map(([k, nome]) => new Option(nome, k)));
  // ids únicos pros labels (a mesma corrida aparece uma vez só, mas o template se repete)
  for (const campo of li.querySelectorAll("[data-campo]")) {
    campo.id = `c${semana}-${posicao}-${campo.dataset.campo}`;
    const label = li.querySelector(`[data-for="${campo.dataset.campo}"]`);
    if (label) label.htmlFor = campo.id;
    if (campo.dataset.campo !== "tipo") campo.value = c[campo.dataset.campo];
  }

  const atualizarResumo = () => {
    fill(li, { resumo: resumoDe(c), descricao: c.descricao });
    li.querySelector('[data-field="descricao"]').classList.toggle("is-hidden", !c.descricao);
  };
  atualizarResumo();
  li.addEventListener("input", (ev) => {
    const campo = ev.target.dataset.campo;
    if (!campo) return;
    // "6,15" vira "6:15" enquanto digita (o teclado do iPhone não tem dois pontos)
    if ((campo === "paceDe" || campo === "paceAte") && comDoisPontos(ev.target.value) !== ev.target.value) {
      const cursor = ev.target.selectionStart;
      ev.target.value = comDoisPontos(ev.target.value);
      ev.target.setSelectionRange(cursor, cursor);
    }
    c[campo] = ev.target.value;
    mudou();
    atualizarResumo();
  });
  li.querySelector('[data-acao="remover-corrida"]').addEventListener("click", () => {
    plano.semanas[semana].splice(posicao, 1);
    mudou();
    renderSemanas();
  });
  return li;
}

// ---------- Formulário ----------

function atualizarDicaDoInicio() {
  const dica = $("#dica-inicio");
  if (!plano.dataInicio) {
    dica.textContent = "";
    return;
  }
  const segunda = segundaDaSemana(plano.dataInicio);
  dica.textContent = `A semana 1 começa na segunda, ${diaMes(segunda)}.`;
}

function renderFormulario({ doModelo = false } = {}) {
  const form = fromTemplate("tpl-form");
  conteudo.replaceChildren(form);
  $("#nome").value = plano.nome;
  $("#objetivo").value = plano.objetivo;
  $("#inicio").value = plano.dataInicio;
  $('[data-role="aviso-modelo"]').classList.toggle("is-hidden", !doModelo);
  $('[data-role="encerrar"]').classList.toggle("is-hidden", !existe);
  atualizarDicaDoInicio();
  renderSemanas();

  $("#nome").addEventListener("input", (ev) => { plano.nome = ev.target.value; mudou(); });
  $("#objetivo").addEventListener("input", (ev) => { plano.objetivo = ev.target.value; mudou(); });
  $("#inicio").addEventListener("change", (ev) => {
    plano.dataInicio = ev.target.value;
    mudou();
    atualizarDicaDoInicio();
    renderSemanas();
  });
  $('[data-acao="adicionar-semana"]').addEventListener("click", () => {
    plano.semanas.push([]);
    mudou();
    renderSemanas();
  });
  $('[data-acao="encerrar"]')?.addEventListener("click", encerrar);
  $("#form-plano").addEventListener("submit", salvar);
  $("#barra").classList.remove("is-hidden");
}

function renderComecar() {
  const escolha = fromTemplate("tpl-comecar");
  conteudo.replaceChildren(escolha);
  $('[data-acao="modelo"]').addEventListener("click", () => {
    plano = {
      nome: MODELO_VOLTA_10KM.nome,
      objetivo: MODELO_VOLTA_10KM.objetivo,
      dataInicio: inicioPadrao(),
      semanas: MODELO_VOLTA_10KM.semanas.map((corridas) => corridas.map(paraTela)),
    };
    alterado = true;
    renderFormulario({ doModelo: true });
  });
  $('[data-acao="branco"]').addEventListener("click", () => {
    plano = { nome: "", objetivo: "", dataInicio: inicioPadrao(), semanas: [[corridaNova()]] };
    renderFormulario();
  });
}

// ---------- Salvar e encerrar ----------

function mudou() {
  alterado = true;
  $("#erro").classList.add("is-hidden");
}

function mostrarErro(msg) {
  const erro = $("#erro");
  erro.textContent = msg;
  erro.classList.remove("is-hidden");
}

const mensagemDeErro = (err, padrao) =>
  fila.valeTentarDeNovo(err) ? "Não foi possível falar com o servidor. Confira a internet e tente de novo." : err.message || padrao;

// Converte o que foi digitado. Erro de leitura devolve a mensagem (com a semana e a corrida) e abre a corrida.
function corpo() {
  if (!plano.nome.trim()) return "Dê um nome ao plano.";
  if (!plano.dataInicio) return "Escolha a semana em que o plano começa.";
  if (!plano.semanas.some((s) => s.length)) return "Coloque pelo menos uma corrida no plano.";
  const semanas = [];
  for (const [i, corridas] of plano.semanas.entries()) {
    const convertidas = [];
    for (const [j, c] of corridas.entries()) {
      const onde = `Semana ${i + 1}, corrida ${j + 1}`;
      const falha = (msg) => {
        c.aberta = true;
        renderSemanas();
        return `${onde}: ${msg}`;
      };
      const duracaoMin = c.duracao.trim() ? Number(c.duracao) : null;
      if (c.duracao.trim() && !Number.isInteger(duracaoMin)) return falha("o tempo é em minutos inteiros (ex.: 30).");
      const distanciaKm = parseNum(c.distancia);
      if (c.distancia.trim() && distanciaKm == null) return falha("confira a distância (ex.: 6,5).");
      const paceDeSeg = lerPace(c.paceDe);
      const paceAteSeg = lerPace(c.paceAte);
      if ((c.paceDe.trim() && paceDeSeg == null) || (c.paceAte.trim() && paceAteSeg == null)) {
        return falha("escreva o pace como 6:15.");
      }
      if (duracaoMin == null && distanciaKm == null && !c.descricao.trim()) {
        return falha("informe o tempo, a distância ou uma descrição.");
      }
      convertidas.push({ id: c.id, diaSemana: c.dia || null, tipo: c.tipo, duracaoMin, distanciaKm, paceDeSeg, paceAteSeg, descricao: c.descricao });
    }
    semanas.push({ corridas: convertidas });
  }
  return { nome: plano.nome, objetivo: plano.objetivo, dataInicio: plano.dataInicio, semanas };
}

async function salvar(ev) {
  ev.preventDefault();
  const body = corpo();
  if (typeof body === "string") return mostrarErro(body);
  const botao = $("#salvar");
  botao.disabled = true;
  try {
    await api.put(`/professor/alunos/${alunoId}/plano-corrida`, body);
    alterado = false;
    irPara(`corrida.html?aluno=${alunoId}&salvo=plano`);
  } catch (err) {
    mostrarErro(mensagemDeErro(err, "Não foi possível salvar o plano."));
    botao.disabled = false;
  }
}

async function encerrar() {
  if (!confirm("Encerrar o plano de corrida? Ele sai da tela do aluno; as corridas feitas continuam no histórico.")) return;
  try {
    await api.delete(`/professor/alunos/${alunoId}/plano-corrida`);
    alterado = false;
    irPara(`corrida.html?aluno=${alunoId}&salvo=encerrado`);
  } catch (err) {
    mostrarErro(mensagemDeErro(err, "Não foi possível encerrar o plano."));
  }
}

addEventListener("beforeunload", (ev) => {
  if (alterado) ev.preventDefault();
});
// Sessão expirada: o rascunho não fica guardado, mas também não adianta perguntar
addEventListener("sessao-expirada", () => { alterado = false; });

// ---------- Tela ----------

async function carregar() {
  let painel;
  try {
    painel = await api.get(`/professor/alunos/${alunoId}/corridas`);
  } catch (e) {
    if (e.status === 404) return showError(conteudo, e.message);
    return showError(conteudo, "Não foi possível carregar o plano. Confira a internet e tente de novo.", carregar);
  }
  $("#contexto").textContent = painel.aluno.nome;
  document.title = `Plano de corrida de ${painel.aluno.nome}`;
  if (!painel.plano) return renderComecar();

  existe = true;
  $("#titulo").textContent = "Editar plano";
  plano = {
    nome: painel.plano.nome,
    objetivo: painel.plano.objetivo ?? "",
    dataInicio: painel.plano.dataInicio,
    semanas: painel.plano.semanas.map((s) => s.corridas.map(paraTela)),
  };
  renderFormulario();
}

async function iniciar() {
  try {
    await exigirPerfil("PROFESSOR");
  } catch {
    return showError(conteudo, "Não foi possível carregar o plano. Confira a internet e tente de novo.", iniciar);
  }
  if (!alunoId) return irPara("alunos.html");
  $("#voltar").href = `corrida.html?aluno=${alunoId}`;
  carregar();
}

iniciar();
