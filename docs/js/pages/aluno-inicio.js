// Página: início do aluno (aluno/inicio.html)
// Dados: GET /me (conferência do perfil) e GET /aluno/inicio

import { api } from "../api.js";
import { exigirPerfil } from "../sessao.js";
import { $, fromTemplate, fill, renderWeek, quando, contar, toast, showError, OBJETIVOS, DIAS_DA_SEMANA } from "../ui.js";

const conteudo = $("#conteudo");

function saudacao() {
  const h = new Date().getHours();
  if (h < 12) return "Bom dia";
  if (h < 18) return "Boa tarde";
  return "Boa noite";
}

const DIAS_JAVA = ["SUNDAY", "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY"];

// O treino que a API devolve é o de hoje, a não ser que o aluno já tenha treinado hoje
// ou que a rotina seja por dia da semana e hoje não tenha treino
function treinoEhDeHoje({ proximoTreino: t, treinouHoje }) {
  if (treinouHoje) return false;
  return !t.diaSemana || t.diaSemana === DIAS_JAVA[new Date().getDay()];
}

// "na quarta", "no sábado"
function noDia(diaSemana) {
  const dia = DIAS_DA_SEMANA[diaSemana].toLowerCase();
  return dia === "sábado" || dia === "domingo" ? `no ${dia}` : `na ${dia}`;
}

function renderTreinoDoDia(dados) {
  const { proximoTreino: t, ultimoFeito, treinouHoje } = dados;
  const card = fromTemplate("tpl-proximo");
  const deHoje = treinoEhDeHoje(dados);

  let rotulo;
  if (deHoje) {
    rotulo = "Treino do dia";
  } else if (treinouHoje) {
    rotulo = t.diaSemana
      ? `Treino de hoje feito! O próximo é ${noDia(t.diaSemana)}:`
      : "Treino de hoje feito! O próximo é:";
  } else {
    rotulo = `Hoje é dia de descanso. O próximo treino é ${noDia(t.diaSemana)}:`;
  }

  let detalhe = `${contar(t.totalExercicios, "exercício", "exercícios")}, ${contar(t.totalSeries, "série", "séries")}.`;
  if (ultimoFeito && !treinouHoje) detalhe += ` O último foi o Treino ${ultimoFeito.letra}, ${quando(ultimoFeito.data)}.`;

  fill(card, {
    rotulo,
    nome: t.nome,
    detalhe,
    acao: deHoje ? "Começar treino" : `Ver o Treino ${t.letra}`,
  });
  const link = card.querySelector('[data-link="treino"]');
  link.href = `treino.html?id=${t.id}`;
  if (!deHoje) link.classList.add("btn--outline");
  return card;
}

function renderSemana(semana) {
  const card = fromTemplate("tpl-semana");
  fill(card, { resumo: `${semana.feitos} de ${semana.meta} treinos` });
  renderWeek(card.querySelector(".week"), semana.dias);
  return card;
}

function renderRotina(rotina, deHoje) {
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
      const selo = item.querySelector('[data-role="proximo"]');
      selo.textContent = deHoje ? "Hoje" : "Próximo";
      selo.classList.remove("is-hidden");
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

    const partes = [renderTreinoDoDia(dados), renderSemana(dados.semana)];
    if (dados.rotina.orientacoes) {
      partes.push(fill(fromTemplate("tpl-recado"), { texto: dados.rotina.orientacoes }));
    }
    partes.push(renderRotina(dados.rotina, treinoEhDeHoje(dados)));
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
