// Página: ficha do aluno (professora/aluno-ficha.html?id=ALUNO_ID)
// Dados: GET /professor/alunos/{id}  ->  PUT /professor/alunos/{id}/anotacoes
// Daqui ela vai pra rotina, pra evolução (estatisticas.html), pro peso e medidas (medidas.html)
// e pra corrida (corrida.html).

import { api } from "../api.js";
import { exigirPerfil } from "../sessao.js";
import {
  $, fromTemplate, fill, renderWeek, quando, quandoComHora, iniciais, paramNumero, toast, showError,
  OBJETIVOS, DIFICULDADES,
} from "../ui.js";
import { textoDaDor, textoDoCardio, textoDaMudancaDeCarga, subiu } from "./professora-comum.js";

const alunoId = paramNumero("id");
const conteudo = $("#conteudo");

// "Treinos A, B e C em sequência, meta de 3 por semana. Próximo: Treino C."
function resumoDaRotina(r) {
  const letras = r.letras.length > 1
    ? `${r.letras.slice(0, -1).join(", ")} e ${r.letras.at(-1)}`
    : r.letras[0];
  if (!letras) return "Ainda sem treinos. Abra a rotina pra montar o primeiro.";
  const divisao = r.tipoDivisao === "SEQUENCIA"
    ? `em sequência, meta de ${r.metaSemanal} por semana`
    : `por dia da semana, ${r.metaSemanal} por semana`;
  const proximo = r.proximoTreino ? ` Próximo: Treino ${r.proximoTreino.letra}.` : "";
  return `${r.letras.length > 1 ? "Treinos" : "Treino"} ${letras} ${divisao}.${proximo}`;
}

function renderRotina(ficha) {
  const r = ficha.rotina;
  if (!r) {
    const card = fromTemplate("tpl-sem-rotina");
    card.querySelector('[data-link="nova"]').href = `rotina-nova.html?aluno=${ficha.id}`;
    return card;
  }
  const card = fromTemplate("tpl-rotina");
  fill(card, {
    nome: r.nome,
    resumo: resumoDaRotina(r),
    objetivo: OBJETIVOS[r.objetivo] ?? r.objetivo,
    dificuldade: DIFICULDADES[r.dificuldade] ?? r.dificuldade,
  });
  card.querySelector('[data-link="rotina"]').href = `rotina.html?id=${r.id}`;
  card.querySelector('[data-link="nova"]').href = `rotina-nova.html?aluno=${ficha.id}`;
  return card;
}

function renderUltimo(t) {
  const card = fromTemplate("tpl-ultimo");
  let resumo = `Treino ${t.letra}: ${t.treino.replace(/^Treino [A-Z]: /, "")}`;
  if (t.cardios.length) resumo += `, com ${t.cardios.map(textoDoCardio).join(" e ")}`;
  fill(card, { quando: quandoComHora(t.registradaEm), resumo, observacao: t.observacao });
  if (t.observacao) card.querySelector('[data-field="observacao"]').classList.remove("is-hidden");

  const dor = textoDaDor(t.dor);
  if (dor) {
    fill(card, { dor: `${dor}.` });
    card.querySelector('[data-role="dor"]').classList.remove("is-hidden");
  }
  for (const m of t.mudancasDeCarga ?? []) {
    const aviso = fromTemplate(subiu(m) ? "tpl-carga-subiu" : "tpl-carga-baixou");
    fill(aviso, { texto: textoDaMudancaDeCarga(m) });
    card.append(aviso);
  }
  return card;
}

function renderSemana(ficha) {
  const card = fromTemplate("tpl-semana");
  renderWeek(card.querySelector(".week"), ficha.semana.dias);
  card.querySelector('[data-link="evolucao"]').href = `estatisticas.html?aluno=${ficha.id}`;
  const ultimo = ficha.ultimoTreino ? quando(ficha.ultimoTreino.data) : "Nunca";
  fill(card, {
    ultimo: ultimo.charAt(0).toUpperCase() + ultimo.slice(1),
    feitos: `${ficha.semana.feitos} de ${ficha.semana.meta}`,
  });
  return card;
}

function renderMedidas(ficha) {
  const card = fromTemplate("tpl-medidas");
  card.querySelector('[data-link="medidas"]').href = `medidas.html?aluno=${ficha.id}`;
  card.querySelector('[data-link="corrida"]').href = `corrida.html?aluno=${ficha.id}`;
  return card;
}

function renderAnotacoes(ficha) {
  const form = fromTemplate("tpl-anotacoes");
  const campo = form.querySelector("textarea");
  const erro = form.querySelector('[data-role="erro"]');
  const botao = form.querySelector('button[type="submit"]');
  campo.value = ficha.anotacoes ?? "";

  form.addEventListener("submit", async (ev) => {
    ev.preventDefault();
    erro.classList.add("is-hidden");
    botao.disabled = true;
    try {
      await api.put(`/professor/alunos/${ficha.id}/anotacoes`, { anotacoes: campo.value });
      toast("Anotações salvas.");
    } catch (e) {
      erro.textContent = e.message;
      erro.classList.remove("is-hidden");
    } finally {
      botao.disabled = false;
    }
  });
  return form;
}

async function carregar() {
  if (!alunoId) {
    location.replace("alunos.html");
    return;
  }
  try {
    await exigirPerfil("PROFESSOR");
    const ficha = await api.get(`/professor/alunos/${alunoId}`);
    document.title = ficha.nome;
    $("#nome").textContent = ficha.nome;
    $("#avatar").textContent = iniciais(ficha.nome);
    $("#contexto").textContent = ficha.rotina ? ficha.rotina.nome : "Sem rotina";

    const partes = [renderRotina(ficha)];
    if (ficha.ultimoTreino) partes.push(renderUltimo(ficha.ultimoTreino));
    if (ficha.semana) partes.push(renderSemana(ficha));
    partes.push(renderMedidas(ficha));
    partes.push(renderAnotacoes(ficha));
    conteudo.replaceChildren(...partes);
  } catch (e) {
    showError(conteudo, e.status === 404 ? e.message : "Não foi possível carregar a ficha do aluno.", carregar);
  }
}

carregar();
