// Página: início do aluno (aluno/inicio.html)
// Dados: GET /me (conferência do perfil) e GET /aluno/inicio

import { api } from "../api.js";
import { exigirPerfil } from "../sessao.js";
import { $, fromTemplate, fill, renderWeek, quando, contar, toast, showError, OBJETIVOS } from "../ui.js";

const conteudo = $("#conteudo");

function saudacao() {
  const h = new Date().getHours();
  if (h < 12) return "Bom dia";
  if (h < 18) return "Boa tarde";
  return "Boa noite";
}

function renderProximo(dados) {
  const { proximoTreino: t, ultimoFeito, treinouHoje, rotina } = dados;
  const card = fromTemplate("tpl-proximo");

  let detalhe = `${contar(t.totalExercicios, "exercício", "exercícios")}, ${contar(t.totalSeries, "série", "séries")}.`;
  if (ultimoFeito) detalhe += ` O último foi o Treino ${ultimoFeito.letra}, ${quando(ultimoFeito.data)}.`;

  fill(card, {
    rotulo: treinouHoje
      ? "Você já treinou hoje. O próximo é"
      : rotina.tipoDivisao === "SEQUENCIA" ? "Próximo da sequência" : "Próximo treino",
    nome: t.nome,
    detalhe,
    acao: treinouHoje ? "Ver o próximo treino" : "Começar treino",
  });
  const link = card.querySelector('[data-link="treino"]');
  link.href = `treino.html?id=${t.id}`;
  if (treinouHoje) link.classList.add("btn--outline");
  return card;
}

function renderSemana(semana) {
  const card = fromTemplate("tpl-semana");
  fill(card, { resumo: `${semana.feitos} de ${semana.meta} treinos` });
  renderWeek(card.querySelector(".week"), semana.dias);
  return card;
}

function renderRotina(rotina) {
  const card = fromTemplate("tpl-rotina");
  fill(card, { objetivo: OBJETIVOS[rotina.objetivo] ?? rotina.objetivo });
  const lista = card.querySelector(".days");
  for (const t of rotina.treinos) {
    const item = fromTemplate("tpl-treino-item");
    fill(item, {
      letra: t.letra,
      nome: t.nome,
      detalhe: t.ultimaData ? `Feito ${quando(t.ultimaData)}` : contar(t.totalExercicios, "exercício", "exercícios"),
    });
    item.querySelector("a").href = `treino.html?id=${t.id}`;
    if (t.proximo) {
      item.querySelector('[data-role="proximo"]').classList.remove("is-hidden");
      item.querySelector('[data-role="seta"]').classList.add("is-hidden");
    }
    lista.append(item);
  }
  return card;
}

async function carregar() {
  try {
    // Primeiro confere o perfil: a professora que abrir esta tela vai pro início dela
    const me = await exigirPerfil("ALUNO");
    // Preenche o cabeçalho antes de buscar os treinos: assim o nome aparece mesmo sem rotina
    $("#saudacao").textContent = saudacao();
    $("#nome").textContent = me.nome;
    $("#avatar").textContent = me.nome.charAt(0).toUpperCase();

    const dados = await api.get("/aluno/inicio");

    const partes = [renderProximo(dados), renderSemana(dados.semana)];
    if (dados.rotina.orientacoes) {
      partes.push(fill(fromTemplate("tpl-recado"), { texto: dados.rotina.orientacoes }));
    }
    partes.push(renderRotina(dados.rotina));
    conteudo.replaceChildren(...partes);
  } catch (e) {
    if (e.status === 404) {
      // Sem rotina ou rotina sem treinos: não é erro, é só esperar a professora montar.
      // A mensagem vem da API; "Tentar de novo" não resolveria nada, então não aparece.
      showError(conteudo, e.message);
      return;
    }
    showError(conteudo, "Não foi possível carregar seus treinos. Confira a internet e tente de novo.", carregar);
  }
}

// Volta da tela de treino com ?finalizado=1
const params = new URLSearchParams(location.search);
if (params.get("finalizado") === "1") {
  toast("Treino registrado. Bom trabalho!");
  history.replaceState(null, "", location.pathname);
}

carregar();
