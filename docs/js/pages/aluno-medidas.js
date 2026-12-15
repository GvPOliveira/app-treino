// Página: peso e medidas do aluno (aluno/medidas.html)
// Dados: GET /aluno/medidas  ->  PUT /aluno/medidas/{data} (cria ou substitui) e DELETE /aluno/medidas/{data}
//
// Uma medição por dia. O formulário é o mesmo pra registrar e pra corrigir: escolher um dia que
// já tem medida preenche os campos, e salvar substitui.

import { api } from "../api.js";
import { exigirPerfil } from "../sessao.js";
import * as fila from "../fila.js";
import { linha } from "../graficos.js";
import { $, fromTemplate, fill, num, parseNum, parseDate, dataCurta, isoLocal, toast, showError } from "../ui.js";

// Os campos na ordem da tela. "principal" fica no topo do formulário; os outros são circunferências.
const CAMPOS = [
  { chave: "pesoKg", nome: "Peso", unidade: "kg", principal: true },
  { chave: "gorduraPercentual", nome: "Gordura", unidade: "%", principal: true },
  { chave: "cinturaCm", nome: "Cintura", unidade: "cm" },
  { chave: "abdomenCm", nome: "Abdômen", unidade: "cm" },
  { chave: "quadrilCm", nome: "Quadril", unidade: "cm" },
  { chave: "peitoCm", nome: "Peito", unidade: "cm" },
  { chave: "bracoCm", nome: "Braço", unidade: "cm" },
  { chave: "coxaCm", nome: "Coxa", unidade: "cm" },
  { chave: "panturrilhaCm", nome: "Panturrilha", unidade: "cm" },
];

const conteudo = $("#conteudo");
let medidas = [];               // da mais nova pra mais antiga, como vem da API
let campoDoGrafico = "pesoKg";

const valorComUnidade = (campo, valor) => (campo.unidade === "%" ? `${num(valor)}%` : `${num(valor)} ${campo.unidade}`);
const doDia = (data) => medidas.find((m) => m.data === data) ?? null;

// ---------- Evolução (gráfico de uma medida) ----------

function renderEvolucao() {
  const card = fromTemplate("tpl-evolucao");
  const select = card.querySelector("select");
  // Só as medidas que o aluno já registrou alguma vez
  const usados = CAMPOS.filter((c) => medidas.some((m) => m[c.chave] != null));
  if (!usados.some((c) => c.chave === campoDoGrafico)) campoDoGrafico = usados[0]?.chave ?? "pesoKg";
  select.append(...usados.map((c) => new Option(c.nome, c.chave, false, c.chave === campoDoGrafico)));
  select.classList.toggle("is-hidden", usados.length < 2);
  select.addEventListener("change", () => {
    campoDoGrafico = select.value;
    desenharEvolucao(card);
  });
  return card;
}

function desenharEvolucao(card) {
  const campo = CAMPOS.find((c) => c.chave === campoDoGrafico);
  // Do mais antigo pro mais novo, só os dias em que essa medida foi registrada
  const pontos = medidas.filter((m) => m[campo.chave] != null).reverse();
  const numeros = card.querySelector('[data-role="numeros"]');
  const grafico = card.querySelector('[data-role="grafico"]');

  if (!pontos.length) {
    numeros.classList.add("is-hidden");
    grafico.replaceChildren();
    fill(card, { aviso: "Registre sua primeira medida abaixo. O gráfico aparece a partir da segunda." });
    return;
  }
  const primeira = pontos[0];
  const ultima = pontos.at(-1);
  const diferenca = ultima[campo.chave] - primeira[campo.chave];
  const sinal = diferenca > 0 ? "+" : diferenca < 0 ? "−" : "";
  numeros.classList.remove("is-hidden");
  fill(card, {
    ultima: `${valorComUnidade(campo, ultima[campo.chave])}`,
    desdeQuando: pontos.length > 1 ? `Desde ${dataCurta(primeira.data)}` : "Variação",
    variacao: pontos.length > 1 ? `${sinal}${valorComUnidade(campo, Math.abs(diferenca))}` : "–",
    aviso: pontos.length > 1 ? "" : "Registre de novo nos próximos dias pra ver a evolução.",
  });
  if (pontos.length < 2) {
    grafico.replaceChildren();
    return;
  }
  linha(grafico, pontos.map((m) => ({
    data: parseDate(m.data),
    valor: m[campo.chave],
    dica: `${dataCurta(m.data)}: ${valorComUnidade(campo, m[campo.chave])}`,
  })), { unidade: campo.unidade, rotulo: `${campo.nome} ao longo do tempo` });
}

// ---------- Formulário ----------

function renderForm() {
  const card = fromTemplate("tpl-form");
  for (const campo of CAMPOS) {
    const bloco = fromTemplate("tpl-campo");
    fill(bloco, { nome: campo.nome, unidade: campo.unidade });
    const input = bloco.querySelector("input");
    input.id = `campo-${campo.chave}`;
    input.dataset.campo = campo.chave;
    bloco.querySelector("label").htmlFor = input.id;
    card.querySelector(campo.principal ? '[data-role="principais"]' : '[data-role="circunferencias"]').append(bloco);
  }
  const data = card.querySelector("#data");
  data.max = isoLocal(new Date());
  data.value = data.max;
  data.addEventListener("change", () => preencherDoDia(card));
  card.querySelector("form").addEventListener("submit", salvar);
  card.querySelector("form").addEventListener("input", () => $("#erro").classList.add("is-hidden"));
  return card;
}

// Dia que já tem medida: mostra o que está salvo (e salvar substitui). Dia novo: campos vazios.
function preencherDoDia(card = document) {
  const existente = doDia($("#data", card).value);
  for (const campo of CAMPOS) {
    const valor = existente?.[campo.chave];
    $(`[data-campo="${campo.chave}"]`, card).value = valor == null ? "" : num(valor);
  }
  $('[data-role="ja-existe"]', card).classList.toggle("is-hidden", !existente);
  fill(card, { tituloForm: existente ? "Corrigir medida" : "Registrar medida" });
  $("#salvar", card).textContent = existente ? "Salvar correção" : "Salvar medida";
}

function mostrarErro(msg) {
  const erro = $("#erro");
  erro.textContent = msg;
  erro.classList.remove("is-hidden");
}

const mensagemDeErro = (err, padrao) =>
  fila.valeTentarDeNovo(err) ? "Não foi possível falar com o servidor. Confira a internet e tente de novo." : err.message || padrao;

async function salvar(ev) {
  ev.preventDefault();
  const data = $("#data").value;
  if (!data) return mostrarErro("Escolha o dia da medida.");
  const body = {};
  for (const campo of CAMPOS) {
    const texto = $(`[data-campo="${campo.chave}"]`).value.trim();
    const valor = parseNum(texto);
    if (texto && valor == null) return mostrarErro(`Confira o número em ${campo.nome}.`);
    body[campo.chave] = valor;
  }
  if (CAMPOS.every((c) => body[c.chave] == null)) return mostrarErro("Preencha pelo menos uma medida.");

  const botao = $("#salvar");
  botao.disabled = true;
  try {
    const existia = !!doDia(data);
    await api.put(`/aluno/medidas/${data}`, body);
    await recarregar();
    toast(existia ? "Medida corrigida." : "Medida registrada.");
  } catch (err) {
    mostrarErro(mensagemDeErro(err, "Não foi possível salvar a medida."));
    botao.disabled = false;
  }
}

// ---------- Lista ----------

// "79,2 kg · 18,5% gordura · cintura 85 cm"
function textoDosValores(m) {
  return CAMPOS.filter((c) => m[c.chave] != null).map((c) => {
    if (c.chave === "pesoKg") return valorComUnidade(c, m[c.chave]);
    if (c.chave === "gorduraPercentual") return `${num(m[c.chave])}% gordura`;
    return `${c.nome.toLowerCase()} ${valorComUnidade(c, m[c.chave])}`;
  }).join(" · ");
}

function renderLista() {
  const card = fromTemplate("tpl-lista");
  const lista = card.querySelector(".list");
  for (const m of medidas) {
    const li = fromTemplate("tpl-item");
    fill(li, { data: dataCurta(m.data), valores: textoDosValores(m) });
    li.querySelector('[data-acao="editar"]').setAttribute("aria-label", `Corrigir a medida de ${dataCurta(m.data)}`);
    li.querySelector('[data-acao="excluir"]').setAttribute("aria-label", `Excluir a medida de ${dataCurta(m.data)}`);
    li.querySelector('[data-acao="editar"]').addEventListener("click", () => {
      $("#data").value = m.data;
      preencherDoDia();
      $("#form-medida").scrollIntoView({ behavior: "smooth", block: "center" });
    });
    li.querySelector('[data-acao="excluir"]').addEventListener("click", () => excluir(m));
    lista.append(li);
  }
  return card;
}

async function excluir(m) {
  if (!confirm(`Excluir a medida de ${dataCurta(m.data)}?\n\n${textoDosValores(m)}`)) return;
  try {
    await api.delete(`/aluno/medidas/${m.data}`);
    await recarregar();
    toast("Medida excluída.");
  } catch (err) {
    toast(mensagemDeErro(err, "Não foi possível excluir a medida."));
  }
}

// ---------- Tela ----------

function render() {
  const evolucao = renderEvolucao();
  const partes = [evolucao, renderForm()];
  if (medidas.length) partes.push(renderLista());
  conteudo.replaceChildren(...partes);
  preencherDoDia();
  // Depois de estar na tela: o gráfico usa a largura do card
  desenharEvolucao(evolucao);
}

async function recarregar() {
  medidas = await api.get("/aluno/medidas");
  render();
}

async function carregar() {
  try {
    await exigirPerfil("ALUNO");
    await recarregar();
  } catch {
    showError(conteudo, "Não foi possível carregar suas medidas. Confira a internet e tente de novo.", carregar);
  }
}

carregar();
