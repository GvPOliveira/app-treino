// Página: montar ou editar um treino (professora/montar-treino.html)
//   ?rotina=ROTINA_ID  treino novo   ->  POST /professor/rotinas/{id}/treinos
//   ?id=TREINO_ID      editar treino ->  PUT  /professor/treinos/{id}  (e DELETE pra remover)
// O catálogo vem de GET /professor/exercicios; exercício novo vai em POST /professor/exercicios.
//
// Como a tela funciona: o treino inteiro fica num array (exercicios). Digitar num campo só
// atualiza o array; mudanças de estrutura (adicionar, remover, mover, trocar tipo da série)
// atualizam o array e desenham a lista de novo a partir dele. Assim a tela nunca fica
// diferente do que vai ser enviado.

import { api } from "../api.js";
import { exigirPerfil } from "../sessao.js";
import { $, fromTemplate, fill, parseNum, paramNumero, toast, showError, DIAS_DA_SEMANA, duracao, CARDIOS } from "../ui.js";
import { proximaLetra } from "./professora-comum.js";

const treinoId = paramNumero("id");
const rotinaDoEndereco = paramNumero("rotina");
const conteudo = $("#conteudo");

let rotina;          // { id, nome, tipoDivisao, aluno, diasOcupados }
let catalogo = [];   // [{ id, nome, grupoMuscular, cargaPorHalter, porTempo }]
let exercicios = []; // o treino sendo montado
let cardios = [];    // o cardio do treino: [{ momento, tipo, minutos, velocidadeKmh, ... }]
let alterado = false;
let saindo = false;
let editandoExercicio = null; // índice do exercício com a edição do catálogo aberta

// ---------- Rascunho ----------
// Enquanto ela monta, o treino fica guardado no próprio navegador (localStorage), um
// rascunho por treino. Se o salvamento falhar (sessão expirada, sem internet, página
// fechada sem querer), ao abrir de novo a tela o treino volta como estava.
// Sai do navegador quando o treino é salvo ou removido, ou quando ela descarta.
const CHAVE_RASCUNHO = `aryfit:rascunho-treino:${treinoId ? `treino-${treinoId}` : `rotina-${rotinaDoEndereco}`}`;

function guardarRascunho() {
  const dia = $("#dia-semana");
  const rascunho = {
    nome: $("#nome-treino").value,
    diaSemana: dia ? dia.value || null : null,
    exercicios,
    cardios,
    guardadoEm: new Date().toISOString(),
  };
  try {
    localStorage.setItem(CHAVE_RASCUNHO, JSON.stringify(rascunho));
  } catch { /* navegador sem espaço ou em modo privado: segue sem rascunho */ }
}

function lerRascunho() {
  try {
    const r = JSON.parse(localStorage.getItem(CHAVE_RASCUNHO));
    return r && Array.isArray(r.exercicios) ? r : null;
  } catch {
    return null;
  }
}

function apagarRascunho() {
  localStorage.removeItem(CHAVE_RASCUNHO);
}

// A API vai mandar pro login (sessão expirada): o rascunho já está guardado,
// então não precisa perguntar "sair sem salvar?"
window.addEventListener("sessao-expirada", () => {
  saindo = true;
});

const TIPOS = {
  AQUECIMENTO: { curto: "Aquec.", longo: "aquecimento", classe: "set--warmup" },
  TRABALHO: { curto: "Trab.", longo: "trabalho", classe: "set--work" },
};

// ---------- Estado ----------

// id: o da série no banco (null = nova). Na edição ele volta pro backend, que atualiza a série
// no lugar em vez de criar outra: assim o aluno que estiver no meio do treino não perde nada.
function serie(tipo = "TRABALHO", repsMin = 10, repsMax = 12) {
  // carga fica como texto enquanto ela digita ("22,5"); vira número só ao salvar
  return { id: null, tipo, repsMin, repsMax, carga: "", sobraAlvo: null };
}

// Cópia de uma série pra criar outra: a cópia é uma série nova, então sem o id
const copiaDaSerie = (s) => ({ ...s, id: null });

function novoExercicio(ex) {
  const anterior = exercicios.at(-1);
  return {
    id: null,
    exercicio: ex,
    descansoSegundos: anterior?.descansoSegundos ?? 60,
    observacao: "",
    series: [serie(), serie(), serie()],
  };
}

function doServidor(e) {
  return {
    id: e.id,
    exercicio: e.exercicio,
    descansoSegundos: e.descansoSegundos,
    observacao: e.observacao ?? "",
    series: e.series.map((s) => ({
      ...s,
      carga: s.carga == null ? "" : String(s.carga).replace(".", ","),
    })),
  };
}

const inteiroOuNulo = (valor) => (String(valor).trim() === "" ? null : Math.trunc(Number(valor)));

// ---------- Cardio ----------
// Os números ficam como texto enquanto ela digita (como a carga); viram número só ao salvar.

const CAMPOS_NUMERICOS = ["minutos", "velocidadeKmh", "inclinacao", "nivel", "distanciaKm"];
const comoTexto = (n) => (n == null ? "" : String(n).replace(".", ","));

function novoCardio() {
  // Copia o aparelho e o momento do último: normalmente ela repete o padrão
  const anterior = cardios.at(-1);
  return {
    momento: anterior?.momento ?? "DEPOIS", tipo: anterior?.tipo ?? "ESTEIRA",
    minutos: "", velocidadeKmh: "", inclinacao: "", nivel: "", distanciaKm: "", observacao: "",
  };
}

function cardioDoServidor(c) {
  const item = { momento: c.momento, tipo: c.tipo, observacao: c.observacao ?? "" };
  for (const campo of CAMPOS_NUMERICOS) item[campo] = comoTexto(c[campo]);
  return item;
}

function renderCardios(foco) {
  const lista = $("#cardios");
  lista.replaceChildren(...cardios.map((c, i) => {
    const bloco = fromTemplate("tpl-cardio");
    bloco.dataset.indice = i;
    const tipo = bloco.querySelector('[data-campo="tipo"]');
    for (const [valor, { nome }] of Object.entries(CARDIOS)) {
      tipo.append(Object.assign(document.createElement("option"), { value: valor, textContent: nome }));
    }
    for (const input of bloco.querySelectorAll("[data-campo]")) {
      input.id = `cardio-${i}-${input.dataset.campo}`;
      input.value = c[input.dataset.campo] ?? "";
      const label = bloco.querySelector(`[data-for="${input.dataset.campo}"]`);
      if (label) label.htmlFor = input.id;
    }
    // Mostra só os campos daquele aparelho (o tempo vale pra todos)
    const campos = CARDIOS[c.tipo]?.campos ?? [];
    for (const campo of bloco.querySelectorAll("[data-so]")) {
      campo.classList.toggle("is-hidden", !campos.includes(campo.dataset.so));
    }
    return bloco;
  }));
  $("#sem-cardio").classList.toggle("is-hidden", cardios.length > 0);
  if (foco != null) $(`#cardio-${foco}-minutos`)?.focus();
}

function aoMudarCardio(ev) {
  const input = ev.target.closest("[data-campo]");
  if (!input) return;
  const i = Number(input.closest("[data-indice]").dataset.indice);
  cardios[i][input.dataset.campo] = input.value;
  if (input.dataset.campo === "tipo") {
    // Trocou o aparelho: apaga o que não existe nele (ex.: inclinação ao trocar a esteira pela escada)
    const campos = CARDIOS[input.value].campos;
    for (const campo of ["velocidadeKmh", "inclinacao", "nivel", "distanciaKm"]) {
      if (!campos.includes(campo)) cardios[i][campo] = "";
    }
    renderCardios();
    $(`#cardio-${i}-tipo`).focus();
  }
  mudou();
}

function aoClicarCardio(ev) {
  const botao = ev.target.closest('[data-acao="remover-cardio"]');
  if (!botao) return;
  const i = Number(botao.closest("[data-indice]").dataset.indice);
  const nome = CARDIOS[cardios[i].tipo].nome.toLowerCase();
  if (!confirm(`Tirar o cardio (${nome}) do treino?`)) return;
  cardios.splice(i, 1);
  renderCardios();
  $("#adicionar-cardio").focus();
  mudou();
}

function adicionarCardio() {
  cardios.push(novoCardio());
  renderCardios(cardios.length - 1);
  mudou();
}

// Monta a lista pro backend. Devolve uma mensagem se algo óbvio faltar.
function corpoDosCardios() {
  const lista = [];
  for (const c of cardios) {
    const nome = CARDIOS[c.tipo].nome.toLowerCase();
    const campos = CARDIOS[c.tipo].campos;
    const item = { momento: c.momento, tipo: c.tipo, observacao: c.observacao.trim() };
    for (const campo of CAMPOS_NUMERICOS) {
      const texto = String(c[campo] ?? "").trim();
      // Campo que não existe nesse aparelho vai em branco, mesmo se sobrou algo
      if (campo !== "minutos" && !campos.includes(campo)) { item[campo] = null; continue; }
      const valor = parseNum(texto);
      if (texto !== "" && valor == null) return { erro: `No cardio (${nome}), um dos números não é válido.` };
      item[campo] = campo === "minutos" || campo === "nivel" ? (valor == null ? null : Math.trunc(valor)) : valor;
    }
    if (!item.minutos) return { erro: `No cardio (${nome}), informe o tempo.` };
    lista.push(item);
  }
  return { lista };
}

// ---------- Exercícios ----------

const metaDoExercicio = (ex) =>
  `${ex.grupoMuscular}${ex.cargaPorHalter ? ", carga por halter" : ""}${ex.porTempo ? ", por tempo (segundos)" : ""}`;

function renderSerie(s, j, ex, sozinha) {
  const nomeExercicio = ex.nome;
  const tr = fromTemplate("tpl-serie");
  const tipo = TIPOS[s.tipo];
  const n = j + 1;
  tr.classList.add(tipo.classe);
  tr.dataset.serie = j;

  const botaoTipo = tr.querySelector('[data-acao="trocar-tipo"]');
  const small = document.createElement("small");
  small.textContent = tipo.curto;
  botaoTipo.append(String(n), small);
  botaoTipo.setAttribute("aria-label", `Série ${n}, ${tipo.longo}. Toque para trocar o tipo`);

  // Por tempo: a faixa é em segundos (até 600) e não tem sobra, que é contada em repetições
  const campos = ex.porTempo
    ? {
      repsMin: `Mínimo de segundos da série ${n}`,
      repsMax: `Máximo de segundos da série ${n}`,
      carga: `Carga da série ${n} em kg (opcional)`,
    }
    : {
      repsMin: `Mínimo de repetições da série ${n}`,
      repsMax: `Máximo de repetições da série ${n}`,
      carga: `Carga da série ${n} em kg (opcional)`,
      sobraAlvo: `Repetições sobrando na série ${n} (opcional)`,
    };
  if (ex.porTempo) {
    tr.querySelector('[data-input="sobraAlvo"]').closest("td").remove();
    for (const campo of ["repsMin", "repsMax"]) tr.querySelector(`[data-input="${campo}"]`).max = "600";
  }
  for (const [campo, rotulo] of Object.entries(campos)) {
    const input = tr.querySelector(`[data-input="${campo}"]`);
    input.value = s[campo] ?? "";
    input.setAttribute("aria-label", `${rotulo}, ${nomeExercicio}`);
  }

  const remover = tr.querySelector('[data-acao="remover-serie"]');
  remover.setAttribute("aria-label", `Remover série ${n}`);
  remover.disabled = sozinha; // todo exercício precisa de pelo menos uma série
  return tr;
}

function renderExercicio(item, i) {
  const card = fromTemplate("tpl-exercicio");
  const ex = item.exercicio;
  card.dataset.indice = i;
  fill(card, {
    numero: i + 1,
    nome: ex.nome,
    meta: metaDoExercicio(ex),
    colunaCarga: ex.cargaPorHalter ? "Kg/halter" : "Carga",
  });
  if (ex.porTempo) {
    card.querySelector(".sets th.col-range").textContent = "Seg";
    card.querySelector(".sets th.col-rir").remove();
  }
  if (editandoExercicio === i) {
    card.querySelector(".exercise__head").after(renderEdicaoDoExercicio(ex, i));
    card.querySelector('[data-acao="editar-exercicio"]').classList.add("is-hidden");
  }

  const acoes = {
    subir: [`Mover ${ex.nome} para cima`, i === 0],
    descer: [`Mover ${ex.nome} para baixo`, i === exercicios.length - 1],
    "remover-exercicio": [`Remover ${ex.nome}`, false],
  };
  for (const [acao, [rotulo, desligado]] of Object.entries(acoes)) {
    const b = card.querySelector(`[data-acao="${acao}"]`);
    b.setAttribute("aria-label", rotulo);
    b.disabled = desligado;
  }

  const tbody = card.querySelector('[data-role="series"]');
  item.series.forEach((s, j) => tbody.append(renderSerie(s, j, ex, item.series.length === 1)));

  preencherDescansos(card.querySelector('[data-input="descansoSegundos"]'), item.descansoSegundos);

  // Rótulos ligados aos campos por id (cada card precisa de ids diferentes)
  for (const [campo, rotulo] of [["descansoSegundos", "descanso"], ["observacao", "observacao"]]) {
    const input = card.querySelector(`[data-input="${campo}"]`);
    input.id = `${rotulo}-${i}`;
    input.value = item[campo] ?? "";
    card.querySelector(`[data-for="${rotulo}"]`).htmlFor = input.id;
  }
  return card;
}

// ---------- Editar o exercício no catálogo ----------

function renderEdicaoDoExercicio(ex, i) {
  const bloco = fromTemplate("tpl-editar-exercicio");
  for (const input of bloco.querySelectorAll("[data-campo]")) {
    const campo = input.dataset.campo;
    input.id = `edicao-${campo}-${i}`;
    bloco.querySelector(`[data-for="${campo}"]`).htmlFor = input.id;
    if (input.type === "checkbox") input.checked = !!ex[campo];
    else input.value = ex[campo];
  }
  return bloco;
}

// A mudança vale na hora, pra todos os treinos: o catálogo é um só. No treino que está sendo montado,
// os cards desse exercício passam a usar o exercício novo (ex.: a faixa vira segundos).
async function salvarExercicio(card, i) {
  const item = exercicios[i];
  const campo = (nome) => card.querySelector(`[data-campo="${nome}"]`);
  const erro = card.querySelector('[data-role="erro-edicao"]');
  const dados = {
    nome: campo("nome").value.trim(),
    grupoMuscular: campo("grupoMuscular").value.trim(),
    cargaPorHalter: campo("cargaPorHalter").checked,
    porTempo: campo("porTempo").checked,
  };
  if (!dados.nome || !dados.grupoMuscular) {
    erro.textContent = "Preencha o nome e o grupo muscular.";
    erro.classList.remove("is-hidden");
    return;
  }
  const botao = card.querySelector('[data-acao="salvar-exercicio"]');
  botao.disabled = true;
  try {
    const atualizado = await api.put(`/professor/exercicios/${item.exercicio.id}`, dados);
    const mudouAMedida = atualizado.porTempo !== item.exercicio.porTempo;
    catalogo = catalogo.map((ex) => (ex.id === atualizado.id ? atualizado : ex));
    for (const outro of exercicios) {
      if (outro.exercicio.id === atualizado.id) outro.exercicio = atualizado;
    }
    editandoExercicio = null;
    renderExercicios({ indice: i, seletor: '[data-acao="editar-exercicio"]' });
    renderCatalogo();
    guardarRascunho();
    toast(mudouAMedida
      ? `${atualizado.nome} agora é por ${atualizado.porTempo ? "tempo" : "repetições"}: confira a faixa das séries.`
      : `${atualizado.nome} salvo.`);
  } catch (e) {
    erro.textContent = e.message;
    erro.classList.remove("is-hidden");
    botao.disabled = false;
  }
}

// Descanso numa lista de opções em vez de um número solto: com o campo livre em segundos,
// "2" pensando em minutos virava 2 segundos. Um valor antigo fora da lista continua aparecendo.
const DESCANSOS = [30, 45, 60, 90, 120, 150, 180, 240, 300];

function preencherDescansos(select, atual) {
  const valores = DESCANSOS.includes(atual) || atual == null
    ? DESCANSOS
    : [...DESCANSOS, atual].sort((a, b) => a - b);
  select.replaceChildren(...valores.map((s) => new Option(duracao(s), s)));
}

// Desenha a lista de novo. "foco" devolve o foco pra um controle depois de redesenhar,
// senão quem usa leitor de tela ou teclado perde o lugar.
function renderExercicios(foco) {
  $("#exercicios").replaceChildren(...exercicios.map(renderExercicio));
  $("#sem-exercicios").classList.toggle("is-hidden", exercicios.length > 0);
  if (foco) {
    const card = $(`#exercicios > [data-indice="${foco.indice}"]`);
    const alvo = card?.querySelector(foco.seletor);
    if (alvo && !alvo.disabled) alvo.focus();
    else card?.querySelector("button:not(:disabled)")?.focus();
  }
}

function mudou() {
  alterado = true;
  $("#erro").classList.add("is-hidden");
  guardarRascunho();
}

function aoDigitar(ev) {
  const input = ev.target.closest("[data-input]");
  const card = ev.target.closest("[data-indice]");
  if (!input || !card) return;
  const item = exercicios[Number(card.dataset.indice)];
  const campo = input.dataset.input;
  const linha = input.closest("[data-serie]");

  if (linha) {
    const s = item.series[Number(linha.dataset.serie)];
    s[campo] = campo === "carga" ? input.value : inteiroOuNulo(input.value);
  } else {
    item[campo] = campo === "observacao" ? input.value : inteiroOuNulo(input.value);
  }
  mudou();
}

function aoClicar(ev) {
  const botao = ev.target.closest("[data-acao]");
  const card = ev.target.closest("[data-indice]");
  if (!botao || !card) return;
  const i = Number(card.dataset.indice);
  const item = exercicios[i];
  const j = Number(botao.closest("[data-serie]")?.dataset.serie);
  // Mexer na ordem ou na lista com a edição aberta: ela fecharia em outro card. Fecha antes.
  if (["subir", "descer", "remover-exercicio"].includes(botao.dataset.acao)) editandoExercicio = null;

  switch (botao.dataset.acao) {
    // Editar o exercício no catálogo não muda o treino: não conta como alteração (sem mudou())
    case "editar-exercicio":
      editandoExercicio = i;
      renderExercicios({ indice: i, seletor: '[data-campo="nome"]' });
      return;
    case "cancelar-edicao":
      editandoExercicio = null;
      renderExercicios({ indice: i, seletor: '[data-acao="editar-exercicio"]' });
      return;
    case "salvar-exercicio":
      salvarExercicio(card, i);
      return;
    case "subir":
      [exercicios[i - 1], exercicios[i]] = [exercicios[i], exercicios[i - 1]];
      renderExercicios({ indice: i - 1, seletor: '[data-acao="subir"]' });
      break;
    case "descer":
      [exercicios[i], exercicios[i + 1]] = [exercicios[i + 1], exercicios[i]];
      renderExercicios({ indice: i + 1, seletor: '[data-acao="descer"]' });
      break;
    case "remover-exercicio":
      if (!confirm(`Tirar ${item.exercicio.nome} do treino?`)) return;
      exercicios.splice(i, 1);
      renderExercicios({ indice: Math.min(i, exercicios.length - 1), seletor: '[data-acao="remover-exercicio"]' });
      break;
    case "adicionar-aquecimento": {
      // Aquecimento entra depois do último aquecimento (antes das séries de trabalho),
      // copiando o último aquecimento; sem nenhum, uma série leve de 12 a 15
      const ultimoAq = item.series.findLastIndex((x) => x.tipo === "AQUECIMENTO");
      const nova = ultimoAq >= 0 ? copiaDaSerie(item.series[ultimoAq]) : serie("AQUECIMENTO", 12, 15);
      const k = ultimoAq + 1;
      item.series.splice(k, 0, nova);
      renderExercicios({ indice: i, seletor: `[data-serie="${k}"] [data-input="repsMin"]` });
      break;
    }
    case "adicionar-trabalho": {
      // Trabalho vai pro fim, copiando a última de trabalho: normalmente é só mais uma igual
      const ultimaTr = item.series.findLast((x) => x.tipo === "TRABALHO");
      item.series.push(ultimaTr ? copiaDaSerie(ultimaTr) : serie());
      const k = item.series.length - 1;
      renderExercicios({ indice: i, seletor: `[data-serie="${k}"] [data-input="repsMin"]` });
      break;
    }
    case "remover-serie":
      item.series.splice(j, 1);
      renderExercicios({ indice: i, seletor: '[data-acao="adicionar-trabalho"]' });
      break;
    case "trocar-tipo": {
      const s = item.series[j];
      s.tipo = s.tipo === "TRABALHO" ? "AQUECIMENTO" : "TRABALHO";
      renderExercicios({ indice: i, seletor: `[data-serie="${j}"] [data-acao="trocar-tipo"]` });
      break;
    }
    default:
      return;
  }
  mudou();
}

function adicionarAoTreino(ex) {
  exercicios.push(novoExercicio(ex));
  renderExercicios();
  mudou();
  const catalogoEl = $("#catalogo");
  catalogoEl.open = false;
  $("#busca").value = "";
  renderCatalogo();
  $(`#exercicios > [data-indice="${exercicios.length - 1}"]`).scrollIntoView({ behavior: "smooth", block: "center" });
  toast(`${ex.nome} adicionado.`);
}

// ---------- Catálogo ----------

// "Tríceps" e "triceps" acham a mesma coisa
const normalizar = (texto) => texto.normalize("NFD").replace(/[̀-ͯ]/g, "").toLowerCase().trim();

function renderCatalogo() {
  const busca = normalizar($("#busca").value);
  const grupos = new Map();
  for (const ex of catalogo) {
    if (busca && !normalizar(ex.nome).includes(busca)) continue;
    if (!grupos.has(ex.grupoMuscular)) grupos.set(ex.grupoMuscular, []);
    grupos.get(ex.grupoMuscular).push(ex);
  }

  const secoes = [];
  for (const [grupo, lista] of grupos) {
    const secao = fromTemplate("tpl-grupo");
    fill(secao, { grupo });
    const ul = secao.querySelector('[data-role="itens"]');
    for (const ex of lista) {
      const li = fromTemplate("tpl-item");
      fill(li, { nome: ex.nome });
      li.querySelector("button").addEventListener("click", () => adicionarAoTreino(ex));
      ul.append(li);
    }
    secoes.push(secao);
  }
  $("#grupos").replaceChildren(...secoes);
  $("#nada-encontrado").classList.toggle("is-hidden", secoes.length > 0);

  const nomes = [...new Set(catalogo.map((ex) => ex.grupoMuscular))];
  $("#grupos-existentes").replaceChildren(...nomes.map((g) => Object.assign(document.createElement("option"), { value: g })));
}

function mostrarFormNovo(mostrar) {
  const form = $("#form-novo");
  form.classList.toggle("is-hidden", !mostrar);
  $("#abrir-novo").classList.toggle("is-hidden", mostrar);
  $("#erro-novo").classList.add("is-hidden");
  if (mostrar) {
    form.nome.value = $("#busca").value.trim();
    form.nome.focus();
  } else {
    form.reset();
  }
}

async function criarExercicio(ev) {
  ev.preventDefault();
  const form = ev.target;
  const erro = $("#erro-novo");
  const botao = form.querySelector('[type="submit"]');
  const dados = {
    nome: form.nome.value.trim(),
    grupoMuscular: form.grupoMuscular.value.trim(),
    cargaPorHalter: form.cargaPorHalter.checked,
    porTempo: form.porTempo.checked,
  };
  if (!dados.nome || !dados.grupoMuscular) {
    erro.textContent = "Preencha o nome e o grupo muscular.";
    erro.classList.remove("is-hidden");
    return;
  }
  botao.disabled = true;
  try {
    const ex = await api.post("/professor/exercicios", dados);
    catalogo.push(ex);
    catalogo.sort((a, b) => a.grupoMuscular.localeCompare(b.grupoMuscular, "pt-BR") || a.nome.localeCompare(b.nome, "pt-BR"));
    mostrarFormNovo(false);
    adicionarAoTreino(ex);
  } catch (e) {
    erro.textContent = e.message;
    erro.classList.remove("is-hidden");
  } finally {
    botao.disabled = false;
  }
}

// ---------- Salvar e remover ----------

function mostrarErro(mensagem) {
  const erro = $("#erro");
  erro.textContent = mensagem;
  erro.classList.remove("is-hidden");
  erro.scrollIntoView({ behavior: "smooth", block: "center" });
}

// Monta o corpo do POST/PUT. Devolve uma mensagem se algo óbvio faltar
// (o backend valida tudo de novo; aqui é só pra avisar antes, com uma mensagem melhor).
function corpoDoTreino() {
  const nome = $("#nome-treino").value.trim();
  if (!nome) return { erro: "Dê um nome pro treino." };
  if (!exercicios.length) return { erro: "Adicione pelo menos um exercício." };

  const lista = [];
  for (const item of exercicios) {
    const nomeEx = item.exercicio.nome;
    const series = [];
    for (const s of item.series) {
      if (s.repsMin == null || s.repsMax == null) {
        return { erro: `Preencha ${item.exercicio.porTempo ? "o tempo" : "as repetições"} de todas as séries de ${nomeEx}.` };
      }
      const carga = parseNum(s.carga);
      if (String(s.carga).trim() !== "" && carga == null) return { erro: `A carga de ${nomeEx} não é um número.` };
      // Por tempo não tem sobra (o campo nem aparece); uma sobra antiga não vai junto
      const sobraAlvo = item.exercicio.porTempo ? null : s.sobraAlvo;
      series.push({ id: s.id ?? null, tipo: s.tipo, repsMin: s.repsMin, repsMax: s.repsMax, carga, sobraAlvo });
    }
    lista.push({
      id: item.id ?? null,
      exercicioId: item.exercicio.id,
      descansoSegundos: item.descansoSegundos,
      observacao: item.observacao,
      series,
    });
  }
  const diaSemana = rotina.tipoDivisao === "DIA_DA_SEMANA" ? $("#dia-semana").value || null : null;
  const doCardio = corpoDosCardios();
  if (doCardio.erro) return { erro: doCardio.erro };
  return { corpo: { nome, diaSemana, exercicios: lista, cardios: doCardio.lista } };
}

function voltarPraRotina() {
  saindo = true;
  apagarRascunho();
  location.href = `rotina.html?id=${rotina.id}`;
}

async function salvar() {
  const { corpo, erro } = corpoDoTreino();
  if (erro) return mostrarErro(erro);
  const botao = $("#salvar");
  botao.disabled = true;
  try {
    if (treinoId) await api.put(`/professor/treinos/${treinoId}`, corpo);
    else await api.post(`/professor/rotinas/${rotina.id}/treinos`, corpo);
    voltarPraRotina();
  } catch (e) {
    mostrarErro(e.message);
    botao.disabled = false;
  }
}

async function remover() {
  const nome = $("#nome-treino").value.trim() || "este treino";
  if (!confirm(`Remover ${nome} da rotina? Isso não pode ser desfeito.`)) return;
  try {
    await api.delete(`/professor/treinos/${treinoId}`);
    voltarPraRotina();
  } catch (e) {
    mostrarErro(e.message);
  }
}

// ---------- Montagem da tela ----------

function montarDia(diaAtual) {
  if (rotina.tipoDivisao !== "DIA_DA_SEMANA") return;
  const select = $("#dia-semana");
  const vazio = Object.assign(document.createElement("option"), { value: "", textContent: "Escolha o dia" });
  select.append(vazio);
  for (const [valor, nome] of Object.entries(DIAS_DA_SEMANA)) {
    const ocupado = rotina.diasOcupados.includes(valor);
    select.append(Object.assign(document.createElement("option"), {
      value: valor,
      textContent: ocupado ? `${nome} (já tem treino)` : nome,
      disabled: ocupado,
    }));
  }
  select.value = diaAtual ?? "";
  select.addEventListener("change", mudou);
  $("#campo-dia").classList.remove("is-hidden");
}

function montarEditor(treino, letra) {
  conteudo.replaceChildren(fromTemplate("tpl-editor"));
  $("#voltar").href = `rotina.html?id=${rotina.id}`;
  $("#voltar-texto").textContent = rotina.nome;
  $("#contexto").textContent = `Treino ${letra} de ${rotina.aluno.nome}`;
  const titulo = treino ? "Editar treino" : "Novo treino";
  $("#titulo").textContent = titulo;
  document.title = titulo;

  const nome = $("#nome-treino");
  nome.value = treino ? treino.nome : `Treino ${letra}: `;
  nome.addEventListener("input", mudou);
  montarDia(treino?.diaSemana);

  exercicios = treino ? treino.exercicios.map(doServidor) : [];
  cardios = treino ? (treino.cardios ?? []).map(cardioDoServidor) : [];
  const rascunho = lerRascunho();
  if (rascunho) {
    nome.value = rascunho.nome;
    if (rascunho.diaSemana && rotina.tipoDivisao === "DIA_DA_SEMANA") $("#dia-semana").value = rascunho.diaSemana;
    exercicios = rascunho.exercicios;
    cardios = rascunho.cardios ?? cardios;
    alterado = true;
    const hora = new Date(rascunho.guardadoEm).toLocaleString("pt-BR", { dateStyle: "short", timeStyle: "short" });
    $("#aviso-rascunho-texto").textContent = `As mudanças de ${hora} que não foram salvas voltaram. Confira e salve.`;
    $("#aviso-rascunho").classList.remove("is-hidden");
    $("#descartar-rascunho").addEventListener("click", () => {
      if (!confirm("Descartar o rascunho e voltar ao treino como está salvo?")) return;
      apagarRascunho();
      saindo = true;
      location.reload();
    });
  }
  renderExercicios();
  renderCatalogo();
  renderCardios();
  const listaCardios = $("#cardios");
  listaCardios.addEventListener("input", aoMudarCardio);
  listaCardios.addEventListener("click", aoClicarCardio);
  $("#adicionar-cardio").addEventListener("click", adicionarCardio);

  const lista = $("#exercicios");
  lista.addEventListener("input", aoDigitar);
  lista.addEventListener("click", aoClicar);
  // Enter num campo fecharia o teclado salvando o treino sem querer: aqui ele só fecha o teclado
  $("#form-treino").addEventListener("keydown", (ev) => {
    if (ev.key === "Enter" && ev.target.matches("input")) {
      ev.preventDefault();
      ev.target.blur();
    }
  });
  $("#form-treino").addEventListener("submit", (ev) => ev.preventDefault());

  $("#busca").addEventListener("input", renderCatalogo);
  $("#abrir-novo button").addEventListener("click", () => mostrarFormNovo(true));
  $("#cancelar-novo").addEventListener("click", () => mostrarFormNovo(false));
  $("#form-novo").addEventListener("submit", criarExercicio);

  if (treino) {
    const botaoRemover = $("#remover");
    botaoRemover.classList.remove("is-hidden");
    botaoRemover.addEventListener("click", remover);
  }
  $("#salvar").addEventListener("click", salvar);
  $("#barra").classList.remove("is-hidden");
}

// Avisa antes de sair com mudanças que não foram salvas
window.addEventListener("beforeunload", (ev) => {
  if (alterado && !saindo) ev.preventDefault();
});

async function carregar() {
  if (!treinoId && !rotinaDoEndereco) {
    location.replace("alunos.html");
    return;
  }
  try {
    await exigirPerfil("PROFESSOR");
    const [lista, dados] = await Promise.all([
      api.get("/professor/exercicios"),
      treinoId ? api.get(`/professor/treinos/${treinoId}`) : api.get(`/professor/rotinas/${rotinaDoEndereco}`),
    ]);
    catalogo = lista;
    if (treinoId) {
      rotina = dados.rotina;
      montarEditor(dados, dados.letra);
    } else {
      const letra = proximaLetra(dados.treinos.map((t) => t.letra));
      if (!letra) throw Object.assign(new Error("Esta rotina já tem o máximo de treinos (até a letra Z)."), { status: 404 });
      rotina = {
        id: dados.id,
        nome: dados.nome,
        tipoDivisao: dados.tipoDivisao,
        aluno: dados.aluno,
        diasOcupados: dados.treinos.map((t) => t.diaSemana).filter(Boolean),
      };
      montarEditor(null, letra);
    }
  } catch (e) {
    showError(conteudo, e.status === 404 ? e.message : "Não foi possível carregar o treino.", () => location.reload());
  }
}

carregar();
