// Página: início do aluno (aluno/inicio.html)
// Dados: GET /me (conferência do perfil), GET /aluno/inicio e GET /aluno/corridas/hoje
//
// O que há pra fazer hoje vem primeiro: o treino do dia ou a corrida marcada pra hoje.

import { api } from "../api.js";
import { exigirPerfil } from "../sessao.js";
import * as fila from "../fila.js";
import { $, fromTemplate, fill, renderWeek, quando, contar, toast, showError, isoLocal, OBJETIVOS, DIAS_DA_SEMANA } from "../ui.js";
import { TIPOS_CORRIDA, textoDaPrevista, textoDaFeita } from "../corrida.js";

const conteudo = $("#conteudo");
let me = null; // aluno logado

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

// temCorrida: há corrida pra fazer hoje. Aí o dia sem treino não é "descanso", só não tem musculação.
function renderTreinoDoDia(dados, temCorrida) {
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
  } else if (temCorrida) {
    rotulo = `Hoje não tem musculação. O próximo treino é ${noDia(t.diaSemana)}:`;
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

// ---------- Corrida de hoje ----------

// As corridas da resposta, se ela é de hoje. Sem internet, a resposta guardada no celular pode ser
// de outro dia (o aviso de ontem não vale hoje). Se a busca falhou, o início aparece sem o aviso.
function corridasDeHoje(resultado) {
  if (resultado.status !== "fulfilled" || resultado.value.data !== isoLocal(new Date())) return [];
  return resultado.value.corridas;
}

// principal: o botão cheio só quando a corrida é a primeira coisa do dia (senão é o do treino)
function renderCorridaDeHoje(c, principal) {
  const card = fromTemplate("tpl-corrida-hoje");
  const alvo = textoDaPrevista(c);
  const link = card.querySelector('[data-link="corrida"]');
  fill(card, {
    rotulo: c.feita ? "Corrida de hoje feita!" : "Hoje tem corrida",
    nome: [TIPOS_CORRIDA[c.tipo].nome, alvo].filter(Boolean).join(" · "),
    detalhe: c.feita ? textoDaFeita(c.feita) : c.descricao ?? "",
    acao: c.feita ? "Ver suas corridas" : "Registrar corrida",
  });
  card.querySelector('[data-field="detalhe"]').classList.toggle("is-hidden", !c.feita && !c.descricao);
  link.href = c.feita ? "corrida.html" : `corrida-registrar.html?prevista=${c.id}`;
  if (c.feita || !principal) link.classList.add("btn--outline");
  return card;
}

// O treino do dia e as corridas de hoje, na ordem: o que falta fazer primeiro
function renderDoDia(dados, corridas) {
  const faltaCorrer = corridas.some((c) => !c.feita);
  const corridaPrimeiro = faltaCorrer && !treinoEhDeHoje(dados);
  const treino = renderTreinoDoDia(dados, faltaCorrer);
  const cards = corridas.map((c) => renderCorridaDeHoje(c, corridaPrimeiro));
  return corridaPrimeiro ? [...cards, treino] : [treino, ...cards];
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

// ---------- Treinos guardados no celular (finalizados sem internet) ----------

function renderPendentes() {
  const itens = fila.pendentes(me.id);
  const esperando = itens.filter((i) => !i.erro);
  const cards = [];

  if (esperando.length) {
    const card = fromTemplate("tpl-guardados");
    fill(card, {
      texto: esperando.length === 1
        ? "1 treino ficou guardado no celular. Ele vai ser enviado quando a internet voltar."
        : `${esperando.length} treinos ficaram guardados no celular. Eles vão ser enviados quando a internet voltar.`,
    });
    card.querySelector('[data-acao="enviar"]').addEventListener("click", (ev) => {
      ev.currentTarget.disabled = true;
      enviarGuardados(true);
    });
    cards.push(card);
  }

  for (const item of itens.filter((i) => i.erro)) {
    const card = fromTemplate("tpl-recusado");
    fill(card, { texto: `O treino de ${quando(item.corpo.data)} não foi aceito pelo servidor: ${item.erro}` });
    card.querySelector('[data-acao="descartar"]').addEventListener("click", () => {
      fila.descartar(item.corpo.idCliente);
      card.remove();
    });
    cards.push(card);
  }
  return cards;
}

// Tenta enviar sem travar a tela: o início já apareceu, e com sinal fraco o envio pode demorar
async function enviarGuardados(avisarSeFalhar = false) {
  if (!me || !fila.pendentes(me.id).some((i) => !i.erro)) return;
  const enviados = await fila.enviarPendentes(me.id);
  if (enviados) {
    toast(enviados === 1 ? "O treino guardado foi enviado." : `${enviados} treinos guardados foram enviados.`);
    carregar(); // a semana e o treino do dia mudam com o treino enviado
  } else if (avisarSeFalhar) {
    toast("Ainda sem internet. O treino continua guardado.");
    carregar();
  }
}

window.addEventListener("online", () => enviarGuardados());

async function carregar() {
  try {
    // Primeiro confere o perfil: a professora que abrir esta tela vai pro início dela
    me = await exigirPerfil("ALUNO");
    // Preenche o cabeçalho antes de buscar os treinos: assim o nome aparece mesmo sem rotina
    $("#saudacao").textContent = saudacao();
    $("#nome").textContent = me.nome;
    $("#avatar").textContent = me.nome.charAt(0).toUpperCase();

    // As duas buscas juntas. A da corrida não derruba o início: se falhar, só fica sem o aviso.
    const [inicio, corrida] = await Promise.allSettled([api.get("/aluno/inicio"), api.get("/aluno/corridas/hoje")]);
    const corridas = corridasDeHoje(corrida);
    if (inicio.status === "rejected") {
      if (inicio.reason.status === 404) return semRotina(inicio.reason, corridas);
      throw inicio.reason;
    }
    const dados = inicio.value;

    const partes = [...renderPendentes(), ...renderDoDia(dados, corridas), renderSemana(dados.semana)];
    if (dados.rotina.orientacoes) {
      partes.push(fill(fromTemplate("tpl-recado"), { texto: dados.rotina.orientacoes }));
    }
    partes.push(renderRotina(dados.rotina, treinoEhDeHoje(dados)), fromTemplate("tpl-atalhos"));
    conteudo.replaceChildren(...partes);
    enviarGuardados();
  } catch {
    showError(conteudo, "Não foi possível carregar seus treinos. Confira a internet e tente de novo.", carregar);
  }
}

// Sem rotina ou rotina sem treinos: não é erro, é só esperar a professora montar. A mensagem vem
// da API; "Tentar de novo" não resolveria nada, então não aparece. A corrida de hoje (se tiver) e
// os atalhos continuam: o plano de corrida não depende da rotina.
function semRotina(erro, corridas) {
  showError(conteudo, erro.message);
  conteudo.prepend(...corridas.map((c) => renderCorridaDeHoje(c, true)));
  conteudo.append(fromTemplate("tpl-atalhos"));
}

// Volta da tela de treino com ?finalizado=1
const params = new URLSearchParams(location.search);
if (params.get("finalizado") === "1") {
  toast("Treino registrado. Bom trabalho!");
  history.replaceState(null, "", location.pathname);
} else if (params.get("finalizado") === "guardado") {
  toast("Sem internet: o treino ficou guardado no celular.");
  history.replaceState(null, "", location.pathname);
}

carregar();
