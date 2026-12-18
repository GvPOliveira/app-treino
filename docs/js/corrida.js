// Corrida: nomes, formatos e o modelo de plano. Usado pelas telas de corrida e pelo mock.
// Não mexe na tela (sem DOM), então o mock também pode importar.

// Os tipos, na ordem em que aparecem pra escolher. "dica" explica pra quem não é da corrida.
export const TIPOS_CORRIDA = {
  LEVE: { nome: "Leve", dica: "Rodagem num ritmo em que dá pra conversar" },
  LONGO: { nome: "Longão", dica: "A corrida mais longa da semana, também leve" },
  RITMO: { nome: "Ritmo", dica: "Contínuo e forte, mas controlado: fala só palavras soltas" },
  INTERVALADO: { nome: "Intervalado", dica: "Tiros fortes com recuperação entre eles" },
  PROVA: { nome: "Prova ou teste", dica: "Uma distância no seu máximo, pra medir a evolução" },
};

export const LOCAIS_CORRIDA = { RUA: "Rua", ESTEIRA: "Esteira", PISTA: "Pista", OUTRO: "Outro" };

const dois = (n) => String(n).padStart(2, "0");

// 357 -> "5:57" (minutos:segundos por km)
export function pace(segundos) {
  const total = Math.round(segundos);
  return `${Math.floor(total / 60)}:${dois(total % 60)}`;
}

// 1500 -> "25:00"; 3725 -> "1:02:05"
export function tempo(segundos) {
  const h = Math.floor(segundos / 3600);
  const m = Math.floor((segundos % 3600) / 60);
  const s = segundos % 60;
  return h ? `${h}:${dois(m)}:${dois(s)}` : `${m}:${dois(s)}`;
}

// O tempo como o relógio mostra: "25:00" (min:s), "1:02:05" (h:min:s) ou "25" (só minutos).
// Depois do primeiro número, sempre 2 dígitos ("25:5" é ambíguo e não vale).
// Devolve os segundos, ou null se não der pra entender.
export function lerTempo(texto) {
  const partes = String(texto ?? "").trim().replace(/[.,]/g, ":").split(":");
  if (partes.length > 3 || !/^\d+$/.test(partes[0]) || partes.slice(1).some((p) => !/^\d\d$/.test(p))) return null;
  const n = partes.map(Number);
  if (n.length === 1) return n[0] * 60;
  if (n.at(-1) >= 60 || (n.length === 3 && n[1] >= 60)) return null;
  return n.length === 2 ? n[0] * 60 + n[1] : n[0] * 3600 + n[1] * 60 + n[2];
}

// "5:30" -> 330. Também aceita "5.30" e "5,30" (os segundos sempre com 2 dígitos). null se vazio ou inválido.
export function lerPace(texto) {
  const limpo = String(texto ?? "").trim();
  if (!limpo) return null;
  const partes = limpo.replace(/[.,]/g, ":").split(":");
  if (partes.length !== 2 || !/^\d+$/.test(partes[0]) || !/^\d\d$/.test(partes[1]) || Number(partes[1]) >= 60) return null;
  return Number(partes[0]) * 60 + Number(partes[1]);
}

const nfKm = new Intl.NumberFormat("pt-BR", { maximumFractionDigits: 2 });
// 5.2 -> "5,2 km"
export const km = (n) => `${nfKm.format(n)}\u00a0km`;

// A faixa de pace prevista: "6:15 a 7:00/km", ou um lado só ("6:15/km")
export function faixaDePace(de, ate) {
  if (de != null && ate != null && de !== ate) return `${pace(de)} a ${pace(ate)}/km`;
  const um = de ?? ate;
  return um == null ? "" : `${pace(um)}/km`;
}

// O que a corrida prevista pede, numa linha: "30 min · 6:15 a 7:00/km" ou "6 km".
// A descrição fica fora: a tela mostra embaixo, com mais espaço.
export function textoDaPrevista(p) {
  return [
    p.duracaoMin != null ? `${p.duracaoMin} min` : null,
    p.distanciaKm != null ? km(p.distanciaKm) : null,
    faixaDePace(p.paceDeSeg, p.paceAteSeg) || null,
  ].filter(Boolean).join(" · ");
}

// O que foi feito: "5,2 km em 31:10 · 6:00/km"
export const textoDaFeita = (c) => `${km(c.distanciaKm)} em ${tempo(c.duracaoSeg)} · ${pace(c.paceSeg)}/km`;

// Modelo de plano usado por assessorias pra quem volta a correr depois de uma pausa: 8 semanas,
// 2 ou 3 corridas por semana, quase tudo leve. Primeiro aumenta o tempo; a intensidade (tiros e
// ritmo) só entra depois de 4 semanas de base. A semana 8 alivia antes do teste.
// É ponto de partida: a professora revisa e ajusta antes de salvar.
//
// Os dias vêm na descrição e as corridas, na ordem da semana. Foram pensados pra rotina do aluno
// (pernas na quarta, tornozelo na quinta, fim de semana livre): a corrida forte e a longa nunca caem
// no dia seguinte às pernas, e entre a forte (sexta) e a longa (domingo) fica um dia.
const QUI = "Quinta, depois do treino de tornozelo.";
const SEX = "Sexta, depois da musculação.";
const DOM = "Domingo.";
const L = (duracaoMin, descricao = null) => ({ tipo: "LEVE", duracaoMin, descricao });
const LONGO = (distanciaKm) => ({ tipo: "LONGO", distanciaKm, descricao: `${DOM} Leve, sem olhar o pace.` });
const EDUCATIVOS = "No fim, 4 a 6 educativos: 20 s acelerando solto, com 1 min andando entre eles.";
const AQUECIMENTO = "Aquecimento de 10 min leve, depois";
const FORTE = (tipo, treino) => ({ tipo, duracaoMin: null, distanciaKm: null, descricao: `${SEX} ${AQUECIMENTO} ${treino}` });

export const MODELO_VOLTA_10KM = {
  nome: "Volta aos 10 km",
  objetivo: "Voltar a correr 10 km sem dor, com a maior parte das corridas em ritmo leve (dá pra conversar). "
    + "Dias pensados pra rotina com pernas na quarta: quinta (leve), sexta (a mais puxada) e domingo (a mais longa). "
    + "A corrida forte e a longa nunca no dia seguinte às pernas.",
  semanas: [
    [L(20, `${QUI} Bem leve, dá pra conversar. Se precisar, 4 min correndo e 1 min andando.`),
      L(25, `${DOM} Bem leve: a mais longa da semana.`)],
    [L(25, QUI), L(20, `${SEX} Opcional.`), L(30, `${DOM} A mais longa da semana.`)],
    [L(30, QUI), L(30, `${SEX} ${EDUCATIVOS}`), LONGO(5.5)],
    [L(30, QUI), L(35, `${SEX} ${EDUCATIVOS}`), LONGO(6.5)],
    [L(30, QUI), FORTE("INTERVALADO", "6 x 2 min forte com 2 min de trote."), LONGO(7)],
    [L(35, QUI), FORTE("RITMO", "2 x 10 min em ritmo (fala só palavras soltas) com 3 min de trote."), LONGO(8)],
    [L(35, QUI), FORTE("INTERVALADO", "5 x 1 km no ritmo alvo dos 10 km, com 2 min de trote."), LONGO(9)],
    [L(25, QUI), L(25, `${SEX} Semana mais leve. ${EDUCATIVOS}`),
      { tipo: "PROVA", duracaoMin: null, distanciaKm: 10, descricao: `${DOM} Teste de 10 km (ou 5 km, se o tornozelo pedir).` }],
  ].map((corridas) => corridas.map((c) => ({ paceDeSeg: null, paceAteSeg: null, distanciaKm: null, duracaoMin: null, ...c }))),
};
