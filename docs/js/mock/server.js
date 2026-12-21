// "Backend de mentira" pro GitHub Pages.
// Responde as mesmas rotas e no mesmo formato que a API real
// (ver API.md na raiz do repositório). Os dados ficam no localStorage do
// navegador, então o que você registra continua lá ao recarregar a página.
// Pra voltar aos dados iniciais: abra qualquer página com ?mock-reset=1.
//
// As regras aqui são uma versão simplificada das do backend (pacote service).
// Quem vale de verdade é o backend: o mock só serve pra ver as telas funcionando.

import { MODELO_VOLTA_10KM } from "../corrida.js";

const STORAGE_KEY = "app-treino:mock-db:v5";
// Formatos antigos: v3 sem as telas da professora, v4 sem o id de cada série feita (histórico)
const STORAGE_KEYS_ANTIGAS = ["app-treino:mock-db:v3", "app-treino:mock-db:v4"];
const SESSAO_KEY = "app-treino:mock-sessao"; // perfil de quem "entrou": ALUNO ou PROFESSOR

// ---------- Datas (sempre no fuso local, nunca toISOString) ----------

// java.time.DayOfWeek na ordem do Date.getDay() (domingo = 0)
const DIAS_JAVA = ["SUNDAY", "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY"];

function isoLocal(date) {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, "0");
  const d = String(date.getDate()).padStart(2, "0");
  return `${y}-${m}-${d}`;
}

function daysAgo(n) {
  const d = new Date();
  d.setDate(d.getDate() - n);
  return isoLocal(d);
}

function parseIso(iso) {
  const [y, m, d] = iso.split("-").map(Number);
  return new Date(y, m - 1, d);
}

function startOfWeek(date) {
  const d = new Date(date);
  d.setHours(0, 0, 0, 0);
  d.setDate(d.getDate() - ((d.getDay() + 6) % 7)); // segunda = 0
  return d;
}

// Instante de um registro: o dia às 18h30 (as sessões de exemplo não têm hora)
function instante(iso, hora = 18, minuto = 30) {
  const d = parseIso(iso);
  d.setHours(hora, minuto, 0, 0);
  return d.toISOString();
}

// ---------- Dados iniciais ----------

let nextId = 1000;
const id = () => nextId++;

const AQ = "AQUECIMENTO";
const TR = "TRABALHO";

// Parte do catálogo do backend (V2__anotacoes_e_catalogo.sql): [nome, grupo, carga por halter]
const CATALOGO = [
  ["Supino reto com barra", "Peito", false], ["Supino inclinado com halteres", "Peito", true],
  ["Crucifixo com halteres", "Peito", true], ["Crossover na polia", "Peito", false],
  ["Puxada frontal", "Costas", false], ["Remada baixa", "Costas", false],
  ["Remada unilateral com halter", "Costas", true], ["Barra fixa", "Costas", false],
  ["Desenvolvimento com halteres", "Ombros", true], ["Elevação lateral", "Ombros", true],
  ["Rosca direta com barra", "Bíceps", false], ["Rosca martelo", "Bíceps", true],
  ["Tríceps na polia com corda", "Tríceps", false], ["Tríceps testa", "Tríceps", false],
  ["Tríceps francês", "Tríceps", true],
  ["Agachamento livre", "Pernas", false], ["Leg press 45°", "Pernas", false],
  ["Cadeira extensora", "Pernas", false], ["Mesa flexora", "Pernas", false],
  ["Stiff com barra", "Pernas", false], ["Panturrilha em pé", "Pernas", false],
  ["Elevação pélvica", "Glúteos", false], ["Glúteo na polia", "Glúteos", false],
  ["Abdominal supra", "Abdômen", false], ["Prancha", "Abdômen", false, true],
];

function seed() {
  nextId = 1000;
  // O 4º item é "por tempo" (as séries são em segundos)
  const catalogo = CATALOGO.map(([nome, grupoMuscular, cargaPorHalter, porTempo = false]) => ({
    id: id(), nome, grupoMuscular, cargaPorHalter, porTempo,
  }));
  const doCatalogo = (nome) => catalogo.find((c) => c.nome === nome);

  const ex = (nome, descansoSegundos, observacao, series) => ({
    id: id(),
    exercicio: doCatalogo(nome),
    descansoSegundos,
    observacao,
    series: series.map(([tipo, repsMin, repsMax, carga, sobraAlvo], i) => ({
      id: id(), ordem: i + 1, tipo, repsMin, repsMax, carga, sobraAlvo,
    })),
  });

  const treinoA = {
    id: 1, letra: "A", nome: "Treino A: pernas", diaSemana: null,
    exercicios: [
      ex("Agachamento livre", 120, "", [[AQ, 10, 12, 20, null], [TR, 8, 10, 50, 2], [TR, 8, 10, 50, 2], [TR, 8, 10, 50, 2]]),
      ex("Leg press 45°", 90, "", [[TR, 10, 12, 120, 2], [TR, 10, 12, 120, 2], [TR, 10, 12, 120, 2]]),
      ex("Cadeira extensora", 60, "", [[TR, 12, 15, 35, 1], [TR, 12, 15, 35, 1]]),
      ex("Mesa flexora", 60, "", [[TR, 10, 12, 30, 1], [TR, 10, 12, 30, 1]]),
      ex("Panturrilha em pé", 45, "", [[TR, 12, 15, 40, null], [TR, 12, 15, 40, null]]),
    ],
    cardios: [
      { momento: "ANTES", tipo: "ESTEIRA", minutos: 5, velocidadeKmh: 6, inclinacao: 2, nivel: null, distanciaKm: null, observacao: "Aquecimento leve" },
      { momento: "DEPOIS", tipo: "ESCADA", minutos: 10, velocidadeKmh: null, inclinacao: null, nivel: 6, distanciaKm: null, observacao: null },
    ],
  };
  const treinoB = {
    id: 2, letra: "B", nome: "Treino B: peito e tríceps", diaSemana: null,
    exercicios: [
      ex("Supino reto com barra", 90, "Se bater 10 em todas, sobe 2 kg",
        [[AQ, 12, 15, 20, null], [AQ, 8, 10, 30, null], [TR, 8, 10, 40, 2], [TR, 8, 10, 40, 2]]),
      ex("Crucifixo com halteres", 60, "Desce em 3 segundos", [[TR, 10, 12, 12, 2], [TR, 10, 12, 12, 2], [TR, 10, 12, 12, 2]]),
      ex("Tríceps na polia com corda", 60, "", [[AQ, 12, 15, 10, null], [TR, 10, 12, 20, 1], [TR, 10, 12, 20, 1]]),
      // Por tempo: a faixa é em segundos, sem carga
      ex("Prancha", 45, "Quadril alinhado, sem deixar a lombar cair", [[TR, 30, 45, null, null], [TR, 30, 45, null, null]]),
    ],
  };
  const treinoC = {
    id: 3, letra: "C", nome: "Treino C: costas e bíceps", diaSemana: null,
    exercicios: [
      ex("Puxada frontal", 90, "", [[TR, 8, 10, 45, 2], [TR, 8, 10, 45, 2], [TR, 8, 10, 45, 2]]),
      ex("Remada baixa", 90, "", [[TR, 10, 12, 40, 2], [TR, 10, 12, 40, 2], [TR, 10, 12, 40, 2]]),
      ex("Rosca direta com barra", 60, "", [[TR, 8, 10, 20, 1], [TR, 8, 10, 20, 1]]),
      ex("Rosca martelo", 60, "", [[TR, 10, 12, 10, 1], [TR, 10, 12, 10, 1]]),
    ],
  };
  const rotina = {
    id: 10, nome: "Rotina de dezembro", objetivo: "HIPERTROFIA", dificuldade: "INICIANTE",
    tipoDivisao: "SEQUENCIA", treinosPorSemana: 3, ativa: true, dataInicio: daysAgo(42),
    orientacoes: "Descanse de 60 a 90 segundos entre as séries. Se sentir dor nas articulações, pare o exercício e me avise.",
    treinos: [treinoA, treinoB, treinoC],
  };

  // Peso toda semana, e as medidas (cm) uma vez por mês
  const medidas = [[35, 81.2, 20, 88], [28, 80.6, null, null], [21, 80.1, null, null], [14, 80.4, null, null],
    [7, 79.6, null, null], [1, 79.2, 18.5, 85]].map(([dias, pesoKg, gorduraPercentual, cinturaCm]) => ({
    data: daysAgo(dias), pesoKg, gorduraPercentual, cinturaCm, abdomenCm: cinturaCm && cinturaCm + 4,
    quadrilCm: null, peitoCm: null, bracoCm: cinturaCm && 36, coxaCm: null, panturrilhaCm: null,
  }));

  db = { usuario: null, catalogo, rotinas: [rotina], sessoes: [], medidas };

  // Seis semanas de treino em sequência A, B, C, umas 3 por semana (uma semana com 2). As cargas seguem
  // a dupla progressão: as repetições sobem até o topo da faixa; aí a carga sobe e elas voltam pro começo.
  // A cadeira extensora e o tríceps ficam parados, pra demonstração ter "sem progresso" também.
  // Cada linha: [carga, repetições da 1ª série de trabalho] da 1ª, 2ª, 3ª... vez que o exercício foi feito.
  const PROGRESSAO = {
    "Agachamento livre": [[50, 8], [50, 9], [50, 10], [52.5, 8], [52.5, 9], [52.5, 9]],
    "Leg press 45°": [[120, 10], [120, 11], [120, 12], [130, 10], [130, 11], [130, 12]],
    "Cadeira extensora": [[35, 15], [35, 15], [35, 15], [35, 15], [35, 15], [35, 15]],
    "Mesa flexora": [[30, 10], [30, 11], [30, 11], [30, 12], [32, 10], [32, 11]],
    "Panturrilha em pé": [[40, 12], [40, 13], [40, 13], [40, 14], [40, 15], [40, 15]],
    "Supino reto com barra": [[36, 9], [36, 10], [38, 8], [38, 9], [38, 10]],
    "Crucifixo com halteres": [[12, 10], [12, 11], [12, 12], [12, 12], [12, 12]],
    "Tríceps na polia com corda": [[20, 12], [20, 12], [20, 12], [20, 12], [20, 12]],
    "Prancha": [[0, 30], [0, 35], [0, 40], [0, 40], [0, 45]], // segundos
    "Puxada frontal": [[45, 8], [45, 9], [45, 10], [47.5, 8], [47.5, 9]],
    "Remada baixa": [[40, 10], [40, 12], [42.5, 10], [42.5, 11], [42.5, 12]],
    "Rosca direta com barra": [[20, 8], [20, 9], [20, 9], [20, 10], [22, 8]],
    "Rosca martelo": [[10, 10], [10, 11], [10, 12], [12, 10], [12, 10]],
  };
  const vezes = new Map(); // quantas vezes cada exercício já foi feito
  const feitas = (treino) => treino.exercicios.flatMap((e) => {
    const k = vezes.get(e.exercicio.nome) ?? 0;
    vezes.set(e.exercicio.nome, k + 1);
    const [carga, reps] = PROGRESSAO[e.exercicio.nome][k];
    let trabalho = 0;
    return e.series.map((s) => (s.tipo === TR
      // As séries depois da primeira saem com uma repetição a menos, como costuma ser
      ? { seriePrevistaId: s.id, carga, reps: trabalho++ === 0 ? reps : reps - 1, sobra: s.sobraAlvo }
      : { seriePrevistaId: s.id, carga: s.carga, reps: s.repsMax, sobra: null }));
  });

  const DIAS = [41, 39, 37, 34, 32, 30, 27, 25, 20, 18, 16, 13, 11, 9, 6, 2];
  const treinos = [treinoA, treinoB, treinoC];
  DIAS.forEach((dias, i) => {
    const treino = treinos[i % 3];
    const ultimo = i === DIAS.length - 1;
    registrar({
      treinoId: treino.id,
      series: feitas(treino),
      cardios: treino === treinoA
        ? [{ tipo: "ESTEIRA", minutos: 15, velocidadeKmh: 6, inclinacao: 2, nivel: null, distanciaKm: null }] : [],
      observacao: ultimo ? "Leg press estava ocupado, fiz por último." : "",
      dor: ultimo ? { nivel: 2, locais: ["TORNOZELO"], outroLocal: "" } : null,
    }, daysAgo(dias));
  });

  seedCorrida(db);

  return {
    ...db,
    usuario: {
      id: 1, nome: "Gabriel", perfis: ["ALUNO"],
      anotacoes: "Torceu o tornozelo em outubro. Evitar saltos; na corrida, só rodagem leve no começo.",
    },
    nextId,
  };
}

// Exercício medido em tempo (as "repetições" dele são segundos). Pelo catálogo, que é o de agora.
const porTempo = (exercicioId) => !!db.catalogo.find((c) => c.id === exercicioId)?.porTempo;

// ---------- Estatísticas (no backend: CalculoDeEstatisticas) ----------

const PERIODOS = ["SEMANAS_4", "MESES_3", "TUDO"];

function estatisticas(periodo = "MESES_3") {
  if (!PERIODOS.includes(periodo)) return badRequest("Período inválido.");
  const hoje = isoLocal(new Date());
  const todas = sessoesOrdenadas();
  const inicioDate = new Date();
  if (periodo === "SEMANAS_4") inicioDate.setDate(inicioDate.getDate() - 27);
  if (periodo === "MESES_3") { inicioDate.setMonth(inicioDate.getMonth() - 3); inicioDate.setDate(inicioDate.getDate() + 1); }
  const padrao = periodo === "TUDO" ? hoje : isoLocal(inicioDate);
  // Nunca antes do primeiro treino (Periodo.inicio no backend)
  const primeiro = todas[0]?.data;
  const inicio = primeiro && primeiro <= hoje && (periodo === "TUDO" || primeiro > padrao) ? primeiro : padrao;
  const noPeriodo = (data) => data >= inicio && data <= hoje;
  const doPeriodo = todas.filter((s) => noPeriodo(s.data));

  // Frequência por semana (segunda a domingo)
  const porSemana = new Map();
  for (let d = startOfWeek(parseIso(inicio)); isoLocal(d) <= hoje; d.setDate(d.getDate() + 7)) porSemana.set(isoLocal(d), 0);
  for (const s of doPeriodo) {
    const chave = isoLocal(startOfWeek(parseIso(s.data)));
    porSemana.set(chave, (porSemana.get(chave) ?? 0) + 1);
  }
  const dias = Math.round((parseIso(hoje) - parseIso(inicio)) / 86400000) + 1;
  const rotina = rotinaAtiva();
  const refDoTreino = (treinoId) => {
    const { treino } = acharTreino(treinoId);
    return { id: treino.id, letra: treino.letra, nome: treino.nome };
  };
  // Os dias com treino, pro calendário
  const diasComTreino = [];
  for (const s of doPeriodo) {
    if (diasComTreino.at(-1)?.data !== s.data) diasComTreino.push({ data: s.data, treinos: [] });
    diasComTreino.at(-1).treinos.push(refDoTreino(s.treinoId));
  }

  // História de cada exercício: as séries de trabalho de cada treino e a melhor delas
  const melhor = (a, b) => (b.carga > a.carga || (b.carga === a.carga && b.reps > a.reps) ? b : a);
  const historia = new Map();
  for (const sessao of todas) {
    const doDia = new Map();
    for (const f of sessao.series.filter((x) => x.tipo === TR)) {
      if (!doDia.has(f.exercicioId)) doDia.set(f.exercicioId, []);
      doDia.get(f.exercicioId).push(f);
    }
    for (const [exercicioId, trabalho] of doDia) {
      if (!historia.has(exercicioId)) historia.set(exercicioId, { info: trabalho[0], treinos: [] });
      historia.get(exercicioId).treinos.push({ data: sessao.data, treinoId: sessao.treinoId, trabalho, melhor: trabalho.reduce(melhor) });
    }
  }

  // Passou da melhor série até então: mais carga, ou a mesma carga com mais repetições
  const passou = (a, b) => b.carga > a.carga || (b.carga === a.carga && b.reps > a.reps);
  const exercicios = [];
  const abaixoDaFaixa = [];
  for (const [exercicioId, { info, treinos }] of historia) {
    const semCarga = treinos.every((t) => t.melhor.carga === 0);
    const periodoEx = treinos.filter((t) => noPeriodo(t.data));
    if (periodoEx.length) {
      const pontos = periodoEx.map((t) => ({
        data: t.data, carga: t.melhor.carga, reps: t.melhor.reps,
        series: t.trabalho.map((f) => ({ carga: f.carga, reps: f.reps })),
      }));
      // A última vez que passou da melhor série é o recorde (CalculoDeEstatisticas.ultimaMelhora)
      let ultimaMelhora = 0;
      treinos.forEach((t, i) => { if (i > 0 && passou(treinos[ultimaMelhora].melhor, t.melhor)) ultimaMelhora = i; });
      const recordeT = treinos[ultimaMelhora];
      const semPassar = treinos.length - ultimaMelhora;
      const situacao = treinos.length === 1 ? "NOVO"
        : semPassar >= 4 ? "SEM_PROGRESSO"
          : ultimaMelhora > 0 && noPeriodo(recordeT.data) ? "EVOLUINDO" : "MANTENDO";
      const primeiro = pontos[0];
      const ultimo = pontos.at(-1);
      const maisNovo = periodoEx.at(-1);
      const { rotina: daRotina, treino } = acharTreino(maisNovo.treinoId);
      exercicios.push({
        id: exercicioId, nome: info.nome, cargaPorHalter: info.cargaPorHalter, porTempo: porTempo(exercicioId), semCarga,
        treino: refDoTreino(maisNovo.treinoId),
        repsMin: maisNovo.melhor.previstoRepsMin, repsMax: maisNovo.melhor.previstoRepsMax,
        situacao, treinosSemPassar: semPassar, pontos,
        recorde: { data: recordeT.data, carga: recordeT.melhor.carga, reps: recordeT.melhor.reps },
        variacao: pontos.length > 1 ? (semCarga ? ultimo.reps - primeiro.reps : ultimo.carga - primeiro.carga) : null,
        // Só pra ordenar como a rotina (não vai na resposta)
        ordem: [daRotina.dataInicio, daRotina.treinos.indexOf(treino), treino.exercicios.findIndex((e) => e.exercicio.id === exercicioId)],
      });

      // Abaixo da faixa em pelo menos metade dos treinos (mínimo 2)
      const media = (lista) => lista.reduce((n, x) => n + x, 0) / lista.length;
      const abaixo = periodoEx.filter((t) => t.trabalho[0].previstoRepsMin != null
        && media(t.trabalho.map((f) => f.reps)) < media(t.trabalho.map((f) => f.previstoRepsMin)));
      if (abaixo.length >= 2 && abaixo.length * 2 >= periodoEx.length) {
        const ref = periodoEx.at(-1).trabalho[0];
        abaixoDaFaixa.push({
          exercicioId, exercicio: info.nome, porTempo: porTempo(exercicioId), vezes: abaixo.length, treinos: periodoEx.length,
          mediaReps: Math.round(media(periodoEx.flatMap((t) => t.trabalho.map((f) => f.reps))) * 10) / 10,
          repsMin: ref.previstoRepsMin, repsMax: ref.previstoRepsMax,
        });
      }
    }
  }
  // A rotina mais nova primeiro; dentro dela, A, B, C; dentro do treino, a ordem dos exercícios
  exercicios.sort((a, b) => (a.ordem[0] !== b.ordem[0] ? (a.ordem[0] < b.ordem[0] ? 1 : -1)
    : a.ordem[1] - b.ordem[1] || a.ordem[2] - b.ordem[2] || a.nome.localeCompare(b.nome, "pt-BR")));
  for (const e of exercicios) delete e.ordem;
  const estagnados = exercicios.filter((e) => e.situacao === "SEM_PROGRESSO")
    .map((e) => ({ exercicioId: e.id, exercicio: e.nome, cargaPorHalter: e.cargaPorHalter, porTempo: e.porTempo, semCarga: e.semCarga, treinos: e.treinosSemPassar, carga: e.recorde.carga, reps: e.recorde.reps }))
    .sort((a, b) => b.treinos - a.treinos || a.exercicio.localeCompare(b.exercicio, "pt-BR"));

  const dores = doPeriodo.filter((s) => s.dor?.nivel > 0).reverse().map((s) => ({
    data: s.data, treinoLetra: s.letra, treinoNome: s.treino, nivel: s.dor.nivel, locais: s.dor.locais, outroLocal: s.dor.outroLocal,
  }));

  const cardioPorTipo = new Map();
  for (const c of doPeriodo.flatMap((s) => s.cardios ?? [])) {
    const t = cardioPorTipo.get(c.tipo) ?? { tipo: c.tipo, vezes: 0, minutos: 0 };
    t.vezes++;
    t.minutos += c.minutos;
    cardioPorTipo.set(c.tipo, t);
  }
  const porTipo = [...cardioPorTipo.values()].sort((a, b) => b.minutos - a.minutos);

  return ok({
    aluno: { id: db.usuario.id, nome: db.usuario.nome },
    periodo, inicio, fim: hoje,
    frequencia: {
      metaSemanal: rotina ? metaSemanal(rotina) : null,
      treinos: doPeriodo.length,
      mediaPorSemana: Math.round(doPeriodo.length / Math.max(1, dias / 7) * 10) / 10,
      semanas: [...porSemana].map(([inicioSemana, n]) => ({ inicio: inicioSemana, treinos: n })),
      dias: diasComTreino,
    },
    exercicios,
    atencao: { estagnados, abaixoDaFaixa, dores },
    cardio: { vezes: porTipo.reduce((n, t) => n + t.vezes, 0), minutos: porTipo.reduce((n, t) => n + t.minutos, 0), porTipo },
  });
}

// A evolução de um exercício só: o mesmo item da lista (EstatisticasService.doExercicio)
function evolucaoDoExercicio(exercicioId, periodo) {
  const resposta = estatisticas(periodo);
  if (resposta.status !== 200) return resposta;
  const { aluno, inicio, fim, exercicios } = resposta.body;
  const exercicio = exercicios.find((e) => e.id === exercicioId);
  if (!exercicio) return notFound("Esse exercício não foi feito no período.");
  return ok({ aluno, periodo: resposta.body.periodo, inicio, fim, exercicio });
}

// ---------- Persistência no navegador ----------

let db = null;
db = load();

function load() {
  try {
    for (const antiga of STORAGE_KEYS_ANTIGAS) localStorage.removeItem(antiga);
    if (new URLSearchParams(location.search).get("mock-reset") === "1") localStorage.removeItem(STORAGE_KEY);
    const saved = JSON.parse(localStorage.getItem(STORAGE_KEY));
    if (saved) {
      nextId = saved.nextId;
      saved.medidas ??= [];
      // Dados guardados antes de existir o "por tempo": a prancha passa a ser por tempo
      for (const c of saved.catalogo) c.porTempo ??= c.nome === "Prancha";
      if (!saved.corridas) seedCorrida(saved); // dados guardados antes de existir a corrida
      return saved;
    }
  } catch { /* sem localStorage: usa os dados iniciais em memória */ }
  return seed();
}

function save() {
  db.nextId = nextId;
  try { localStorage.setItem(STORAGE_KEY, JSON.stringify(db)); } catch { /* ignora */ }
}

// ---------- Sessão de login (no backend real é o cookie do Spring Security) ----------

const PROFESSORA = { id: 2, nome: "Professora", perfis: ["PROFESSOR"] };

function usuarioLogado() {
  let perfil = null;
  try { perfil = localStorage.getItem(SESSAO_KEY); } catch { /* sem localStorage */ }
  if (perfil === "PROFESSOR") return PROFESSORA;
  if (perfil === "ALUNO") return eu();
  return null;
}

// O aluno como /me devolve (sem as anotações da professora)
const eu = () => ({ id: db.usuario.id, nome: db.usuario.nome, perfis: db.usuario.perfis });

function guardarSessao(perfil) {
  try {
    if (perfil) localStorage.setItem(SESSAO_KEY, perfil);
    else localStorage.removeItem(SESSAO_KEY);
  } catch { /* ignora */ }
}

// ---------- Consultas ----------

const rotinaAtiva = () => db.rotinas.find((r) => r.ativa) ?? null;
const acharRotina = (rotinaId) => db.rotinas.find((r) => r.id === rotinaId) ?? null;

function acharTreino(treinoId) {
  for (const rotina of db.rotinas) {
    const treino = rotina.treinos.find((t) => t.id === treinoId);
    if (treino) return { rotina, treino };
  }
  return null;
}

function sessoesOrdenadas() {
  return [...db.sessoes].sort((a, b) => (a.data === b.data ? a.id - b.id : a.data < b.data ? -1 : 1));
}

const sessoesDaRotina = (rotina) => {
  const ids = new Set(rotina.treinos.map((t) => t.id));
  return sessoesOrdenadas().filter((s) => ids.has(s.treinoId));
};

const contarSeries = (treino) => treino.exercicios.reduce((n, e) => n + e.series.length, 0);
const ultimaDataDoTreino = (treinoId) => sessoesOrdenadas().filter((s) => s.treinoId === treinoId).at(-1)?.data ?? null;

// Meta da semana: por dia da semana, os dias com treino; em sequência, o que a professora definiu
function metaSemanal(rotina) {
  if (rotina.tipoDivisao === "DIA_DA_SEMANA") {
    const dias = new Set(rotina.treinos.map((t) => t.diaSemana).filter(Boolean));
    if (dias.size) return dias.size;
  }
  return rotina.treinosPorSemana;
}

// ---------- Regras (no backend: RegrasDaRotina e SituacaoDoAluno) ----------

function proximoTreino(rotina) {
  const { treinos } = rotina;
  if (!treinos.length) return null;
  const hoje = isoLocal(new Date());
  if (rotina.tipoDivisao === "DIA_DA_SEMANA") {
    const treinouHoje = db.sessoes.some((s) => s.data === hoje);
    const dia = new Date();
    if (treinouHoje) dia.setDate(dia.getDate() + 1);
    for (let i = 0; i < 7; i++) {
      const doDia = treinos.find((t) => t.diaSemana === DIAS_JAVA[dia.getDay()]);
      if (doDia) return doDia;
      dia.setDate(dia.getDate() + 1);
    }
    return treinos[0];
  }
  // Em sequência: o seguinte ao último feito nesta rotina; depois do último, volta pro primeiro
  const ultima = sessoesDaRotina(rotina).at(-1);
  if (!ultima) return treinos[0];
  const i = treinos.findIndex((t) => t.id === ultima.treinoId);
  return treinos[(i + 1) % treinos.length];
}

function semana(rotina) {
  const hoje = isoLocal(new Date());
  const inicio = startOfWeek(new Date());
  const datasComSessao = new Set(db.sessoes.map((s) => s.data));
  const diasMarcados = new Set(rotina.treinos.map((t) => t.diaSemana).filter(Boolean));
  const dias = [];
  for (let i = 0; i < 7; i++) {
    const d = new Date(inicio);
    d.setDate(d.getDate() + i);
    const data = isoLocal(d);
    let status = "SEM_TREINO";
    if (datasComSessao.has(data)) status = "TREINOU";
    else if (data === hoje) status = "HOJE";
    else if (rotina.tipoDivisao === "DIA_DA_SEMANA" && diasMarcados.has(DIAS_JAVA[d.getDay()]) && data >= rotina.dataInicio) {
      status = data < hoje ? "FALTOU" : "PREVISTO";
    }
    dias.push({ data, status });
  }
  return { meta: metaSemanal(rotina), feitos: dias.filter((d) => d.status === "TREINOU").length, dias };
}

// Última vez que o aluno fez esse exercício (do catálogo, em qualquer treino): séries de trabalho
function ultimaExecucao(exercicioId) {
  for (const sessao of sessoesOrdenadas().reverse()) {
    const feitas = sessao.series.filter((s) => s.exercicioId === exercicioId && s.tipo === TR);
    if (feitas.length) {
      return {
        data: sessao.data,
        carga: Math.max(...feitas.map((s) => s.carga)),
        reps: feitas.map((s) => s.reps),
        podeSubirCarga: podeSubir(feitas),
      };
    }
  }
  return null;
}

// Na última vez bateu o máximo da faixa em todas as séries de trabalho, com a carga prevista (SugestaoDeCarga)
const podeSubir = (feitas) =>
  feitas.length > 0 && feitas.every((s) => s.reps >= s.previstoRepsMax && (s.previstoCarga == null || s.carga >= s.previstoCarga));

// Guarda a sessão com uma cópia do previsto em cada série, como o backend faz:
// assim editar o treino depois não muda o histórico
// Série feita com a cópia do previsto de agora (SerieFeita no backend)
function serieFeita(e, s, f) {
  return {
    id: id(), seriePrevistaId: s.id,
    exercicioId: e.exercicio.id, nome: e.exercicio.nome, cargaPorHalter: e.exercicio.cargaPorHalter, tipo: s.tipo,
    previstoOrdem: s.ordem, previstoRepsMin: s.repsMin, previstoRepsMax: s.repsMax, previstoCarga: s.carga,
    previstoSobraAlvo: s.sobraAlvo ?? null, carga: f.carga, reps: f.reps, sobra: f.sobra ?? null,
  };
}

function registrar(body, data = isoLocal(new Date())) {
  const { treino } = acharTreino(body.treinoId);
  const previstas = new Map(treino.exercicios.flatMap((e) => e.series.map((s) => [s.id, { e, s }])));
  const sessao = {
    id: id(),
    treinoId: treino.id,
    letra: treino.letra,
    treino: treino.nome,
    data,
    registradaEm: data === isoLocal(new Date()) ? new Date().toISOString() : instante(data),
    observacao: body.observacao?.trim() || null,
    dor: body.dor ? { nivel: body.dor.nivel, locais: body.dor.nivel ? body.dor.locais ?? [] : [], outroLocal: body.dor.outroLocal?.trim() || null } : null,
    cardios: body.cardios ?? [],
    series: (body.series ?? []).map((f) => {
      const { e, s } = previstas.get(f.seriePrevistaId);
      return serieFeita(e, s, f);
    }),
  };
  db.sessoes.push(sessao);
  // A carga prevista acompanha a do último treino, pra cima ou pra baixo (SeriePrevista.acompanharCarga).
  // Um treino enviado depois, quando já existe um mais novo, não muda nada.
  for (const f of sessao.series) {
    const s = seriePrevista(f.seriePrevistaId);
    if (s && s.tipo === TR && (s.carga != null || f.carga > 0) && ehDoUltimoTreino(sessao, f)) s.carga = f.carga;
  }
  return sessao;
}

// ---------- Histórico (no backend: HistoricoService) ----------

const TAMANHO_DA_PAGINA = 20;

// A série prevista de uma série feita; null se a professora tirou ela do treino
function seriePrevista(seriePrevistaId) {
  for (const rotina of db.rotinas) {
    for (const treino of rotina.treinos) {
      for (const e of treino.exercicios) {
        const s = e.series.find((x) => x.id === seriePrevistaId);
        if (s) return s;
      }
    }
  }
  return null;
}

// Nenhum treino mais novo (data e, no mesmo dia, ordem de registro) tem essa série: a carga prevista veio deste
function ehDoUltimoTreino(sessao, feita) {
  return !db.sessoes.some((x) => (x.data > sessao.data || (x.data === sessao.data && x.id > sessao.id))
    && x.series.some((f) => f.seriePrevistaId === feita.seriePrevistaId));
}

// O último treino foi corrigido ou excluído: a carga prevista vira "nova", se ainda for a que ele colocou
// (SeriePrevista.trocarCargaDoUltimoTreino). Se a professora mudou depois, fica a dela.
function trocarCargaDoUltimoTreino(sessao, feita, nova) {
  const s = seriePrevista(feita.seriePrevistaId);
  if (!s || s.tipo !== TR || s.carga == null || nova == null || !ehDoUltimoTreino(sessao, feita)) return;
  if (s.carga === feita.carga) s.carga = nova;
}

function itemDoHistorico(sessao) {
  return {
    id: sessao.id, data: sessao.data, letra: sessao.letra, treino: sessao.treino,
    exercicios: new Set(sessao.series.map((s) => s.exercicioId)).size,
    series: sessao.series.length,
    minutosDeCardio: sessao.cardios.reduce((n, c) => n + c.minutos, 0),
    dor: sessao.dor?.nivel ?? null,
  };
}

// As séries do treino que não estão na sessão, na ordem do treino (Sessao.seriesNaoFeitas)
function seriesNaoFeitas(sessao) {
  const treino = acharTreino(sessao.treinoId)?.treino;
  const feitas = new Set(sessao.series.map((s) => s.seriePrevistaId));
  return (treino?.exercicios ?? []).flatMap((e) => e.series.filter((s) => !feitas.has(s.id)).map((s) => ({ e, s })));
}

function detalheDoHistorico(sessao) {
  // Os exercícios na ordem em que foram feitos; depois, os que ficaram sem nenhuma série marcada
  const porExercicio = new Map();
  const grupo = (exercicioId, nome, cargaPorHalter) => {
    if (!porExercicio.has(exercicioId)) {
      porExercicio.set(exercicioId, { nome, cargaPorHalter, porTempo: porTempo(exercicioId), series: [], naoFeitas: [] });
    }
    return porExercicio.get(exercicioId);
  };
  for (const s of sessao.series) grupo(s.exercicioId, s.nome, s.cargaPorHalter).series.push(s);
  for (const { e, s } of seriesNaoFeitas(sessao)) {
    grupo(e.exercicio.id, e.exercicio.nome, e.exercicio.cargaPorHalter).naoFeitas.push(s);
  }
  return {
    id: sessao.id, data: sessao.data, registradaEm: sessao.registradaEm, letra: sessao.letra, treino: sessao.treino,
    observacao: sessao.observacao, dor: sessao.dor, cardios: sessao.cardios,
    cardiosPrevistos: acharTreino(sessao.treinoId)?.treino.cardios ?? [],
    exercicios: [...porExercicio.values()].map((e) => ({
      nome: e.nome, cargaPorHalter: e.cargaPorHalter, porTempo: e.porTempo,
      series: [...e.series].sort((a, b) => a.previstoOrdem - b.previstoOrdem).map((s) => ({
        id: s.id, ordem: s.previstoOrdem, tipo: s.tipo, previstoRepsMin: s.previstoRepsMin, previstoRepsMax: s.previstoRepsMax,
        previstoCarga: s.previstoCarga, previstoSobraAlvo: s.previstoSobraAlvo, carga: s.carga, reps: s.reps, sobra: s.sobra,
      })),
      naoFeitas: e.naoFeitas.map((s) => ({
        seriePrevistaId: s.id, ordem: s.ordem, tipo: s.tipo, previstoRepsMin: s.repsMin, previstoRepsMax: s.repsMax,
        previstoCarga: s.carga, previstoSobraAlvo: s.sobraAlvo ?? null,
      })),
    })),
  };
}

function corrigirSessao(sessao, body) {
  const series = body?.series ?? [];
  const novas = body?.novas ?? [];
  const cardios = body?.cardios ?? [];
  if (!series.length && !novas.length && !cardios.length) {
    return badRequest("O treino precisa de pelo menos uma série ou um cardio. Pra apagar tudo, exclua o treino.");
  }
  const todas = [...series, ...novas];
  if (todas.some((s) => s.carga == null || s.reps == null)) return badRequest("Informe a carga e as repetições de todas as séries.");
  if (todas.some((s) => s.carga < 0 || s.carga > 1000)) return badRequest("A carga pode ser de no máximo 1000 kg.");
  // Só entra série do treino que ainda não está nele (o aluno fez e não marcou)
  const podemEntrar = new Map(seriesNaoFeitas(sessao).map((x) => [x.s.id, x]));
  const acrescentadas = [];
  for (const dados of novas) {
    const prevista = podemEntrar.get(dados.seriePrevistaId);
    if (!prevista) return badRequest("Uma das séries acrescentadas não é deste treino, ou já está nele. Recarregue a página.");
    podemEntrar.delete(dados.seriePrevistaId);
    acrescentadas.push([prevista, dados]);
  }
  const naoCorrigidas = new Map(sessao.series.map((s) => [s.id, s]));
  const corrigidas = [];
  for (const dados of series) {
    const feita = naoCorrigidas.get(dados.id);
    if (!feita) return badRequest("Uma das séries não é deste treino, ou veio repetida. Recarregue a página.");
    naoCorrigidas.delete(dados.id);
    corrigidas.push([feita, dados]);
  }
  // Só mexe nos dados depois de conferir tudo, como a transação do backend
  for (const [feita, dados] of corrigidas) {
    trocarCargaDoUltimoTreino(sessao, feita, dados.carga);
    Object.assign(feita, { carga: dados.carga, reps: dados.reps, sobra: dados.sobra ?? null });
  }
  for (const removida of naoCorrigidas.values()) trocarCargaDoUltimoTreino(sessao, removida, removida.previstoCarga);
  sessao.series = sessao.series.filter((s) => !naoCorrigidas.has(s.id));
  for (const [{ e, s }, dados] of acrescentadas) {
    const nova = serieFeita(e, s, dados);
    sessao.series.push(nova);
    // Igual ao registro: a carga prevista acompanha, se este é o último treino com a série
    if (s.tipo === TR && (s.carga != null || nova.carga > 0) && ehDoUltimoTreino(sessao, nova)) s.carga = nova.carga;
  }
  sessao.cardios = cardios;
  sessao.observacao = body.observacao?.trim() || null;
  if (body.dor) {
    sessao.dor = { nivel: body.dor.nivel, locais: body.dor.nivel ? body.dor.locais ?? [] : [], outroLocal: body.dor.outroLocal?.trim() || null };
  }
  save();
  return noContent();
}

// ---------- Peso e medidas (no backend: MedidaService) ----------

const CAMPOS_MEDIDA = ["pesoKg", "gorduraPercentual", "cinturaCm", "abdomenCm", "quadrilCm", "peitoCm", "bracoCm", "coxaCm", "panturrilhaCm"];
const FAIXAS_MEDIDA = {
  pesoKg: [20, 400, "O peso vai de 20 a 400 kg."],
  gorduraPercentual: [1, 75, "A gordura vai de 1% a 75%."],
};
const FAIXA_CM = [10, 250, "As medidas vão de 10 a 250 cm."];

function registrarMedida(data, body) {
  if (data > isoLocal(new Date())) return badRequest("A data da medida não pode ser no futuro.");
  const medida = { data };
  for (const campo of CAMPOS_MEDIDA) {
    const valor = body?.[campo] ?? null;
    const [min, max, mensagem] = FAIXAS_MEDIDA[campo] ?? FAIXA_CM;
    if (valor != null && (valor < min || valor > max)) return badRequest(mensagem);
    medida[campo] = valor;
  }
  if (CAMPOS_MEDIDA.every((c) => medida[c] == null)) return badRequest("Preencha pelo menos uma medida.");
  const i = db.medidas.findIndex((m) => m.data === data);
  if (i >= 0) db.medidas[i] = medida;
  else db.medidas.push(medida);
  save();
  return i >= 0 ? ok(medida) : created(medida);
}

const listarMedidas = () => ok([...db.medidas].sort((a, b) => (a.data < b.data ? 1 : -1)));

function excluirMedida(data) {
  if (!db.medidas.some((x) => x.data === data)) return notFound("Medida não encontrada.");
  db.medidas = db.medidas.filter((x) => x.data !== data);
  save();
  return noContent();
}

// ---------- Corrida (no backend: CorridaService e ResumoDeCorridas) ----------

// O plano começou há duas semanas (hoje é a semana 3) e já tem corridas feitas, umas avulsas antes dele.
// A corrida mais recente teve dor 4 no tornozelo e ainda não tem a dor do dia seguinte: a demonstração
// mostra o alerta e o pedido de "como ficou no dia seguinte".
function seedCorrida(alvo) {
  const inicio = startOfWeek(new Date());
  inicio.setDate(inicio.getDate() - 21);
  const dia = (n) => { const d = new Date(inicio); d.setDate(d.getDate() + n); return isoLocal(d); };
  const plano = {
    id: id(), nome: MODELO_VOLTA_10KM.nome, objetivo: MODELO_VOLTA_10KM.objetivo, dataInicio: isoLocal(inicio),
    semanas: MODELO_VOLTA_10KM.semanas.length, ativo: true,
    corridas: MODELO_VOLTA_10KM.semanas.flatMap((corridas, i) =>
      corridas.map((c, j) => ({ ...c, id: id(), semana: i + 1, ordem: j + 1 }))),
  };
  const prevista = (semana, ordem) => plano.corridas.find((c) => c.semana === semana && c.ordem === ordem).id;
  const hoje = isoLocal(new Date());
  // [dia a partir da segunda da semana 1, prevista, tipo, local, km, tempo (s), esforço, dor, locais, dor no dia seguinte]
  // Nos dias do modelo: quinta, sexta e domingo. Antes do plano, duas corridas soltas.
  const feitas = [
    [-6, null, "LEVE", "ESTEIRA", 3, 1170, 4, 1, ["TORNOZELO"], 1],
    [-3, null, "LEVE", "RUA", 3.4, 1290, 5, 2, ["TORNOZELO"], 1],
    [3, prevista(1, 1), "LEVE", "RUA", 3.2, 1235, 4, 2, ["TORNOZELO"], 1],
    [6, prevista(1, 2), "LEVE", "RUA", 3.9, 1510, 4, 1, ["TORNOZELO"], 0],
    [10, prevista(2, 1), "LEVE", "RUA", 4, 1540, 4, 1, ["TORNOZELO"], 0],
    [11, prevista(2, 2), "LEVE", "ESTEIRA", 3.2, 1200, 3, 0, [], 0],
    [13, prevista(2, 3), "LEVE", "RUA", 4.7, 1805, 5, 2, ["TORNOZELO"], 2],
    [17, prevista(3, 1), "LEVE", "RUA", 4.9, 1830, 4, 1, ["TORNOZELO"], 1],
    [18, prevista(3, 2), "LEVE", "RUA", 4.8, 1800, 5, 1, ["TORNOZELO"], 1],
    [20, prevista(3, 3), "LONGO", "RUA", 5.5, 2145, 6, 4, ["TORNOZELO"], null],
  ];
  alvo.planosCorrida = [plano];
  alvo.corridas = feitas.filter(([n]) => dia(n) <= hoje).map(([n, previstaId, tipo, local, distanciaKm, duracaoSeg,
    esforco, dorNivel, dorLocais, dorDiaSeguinte]) => ({
    id: id(), previstaId, data: dia(n), tipo, local, distanciaKm, duracaoSeg, esforco, dorNivel, dorLocais,
    dorOutroLocal: null, dorDiaSeguinte: n < 20 ? dorDiaSeguinte : null,
    observacao: n === 20 ? "Senti o tornozelo na descida da ponte." : null,
  }));
}

const planoAtivo = () => db.planosCorrida.find((p) => p.ativo) ?? null;
const segundaDaSemana = (iso) => isoLocal(startOfWeek(parseIso(iso)));
const maisDias = (iso, n) => { const d = parseIso(iso); d.setDate(d.getDate() + n); return isoLocal(d); };
const paceDe = (c) => Math.round(c.duracaoSeg / c.distanciaKm);
const acharPrevista = (previstaId) =>
  db.planosCorrida.flatMap((p) => p.corridas).find((c) => c.id === previstaId) ?? null;

function corridaParaResposta(c) {
  const p = c.previstaId == null ? null : acharPrevista(c.previstaId);
  return {
    ...c, paceSeg: paceDe(c),
    prevista: p && { id: p.id, semana: p.semana, tipo: p.tipo, duracaoMin: p.duracaoMin, distanciaKm: p.distanciaKm,
      paceDeSeg: p.paceDeSeg, paceAteSeg: p.paceAteSeg, descricao: p.descricao },
  };
}

function planoParaResposta(plano, hoje) {
  const semanaAtual = Math.floor(Math.round((parseIso(hoje) - parseIso(plano.dataInicio)) / 86400000) / 7) + 1;
  const semanas = [];
  for (let numero = 1; numero <= plano.semanas; numero++) {
    const inicio = maisDias(plano.dataInicio, (numero - 1) * 7);
    semanas.push({
      numero, inicio, fim: maisDias(inicio, 6),
      corridas: plano.corridas.filter((c) => c.semana === numero).sort((a, b) => a.ordem - b.ordem).map((p) => {
        const feita = db.corridas.find((c) => c.previstaId === p.id);
        const { semana, ordem, ...prevista } = p;
        prevista.diaSemana ??= null; // planos salvos antes do campo existir
        const data = prevista.diaSemana ? maisDias(inicio, (DIAS_JAVA.indexOf(prevista.diaSemana) + 6) % 7) : null;
        return { ...prevista, data, feita: feita ? { id: feita.id, data: feita.data, distanciaKm: feita.distanciaKm,
          duracaoSeg: feita.duracaoSeg, paceSeg: paceDe(feita) } : null };
      }),
    });
  }
  return { id: plano.id, nome: plano.nome, objetivo: plano.objetivo, dataInicio: plano.dataInicio,
    dataFim: maisDias(plano.dataInicio, plano.semanas * 7 - 1), totalSemanas: plano.semanas, semanaAtual, semanas };
}

// Da semana da primeira corrida (no máximo 12 pra trás) até a atual, como o ResumoDeCorridas
function semanasDeCorrida(corridas, hoje) {
  if (!corridas.length) return [];
  const porSemana = new Map();
  for (const c of corridas) {
    const s = segundaDaSemana(c.data);
    porSemana.set(s, [...(porSemana.get(s) ?? []), c]);
  }
  const atual = segundaDaSemana(hoje);
  const limite = maisDias(atual, -7 * 11);
  const primeira = [...porSemana.keys()].sort()[0];
  const somaKm = (lista) => lista.reduce((t, c) => t + c.distanciaKm, 0);
  const semanas = [];
  for (let s = primeira > limite ? primeira : limite; s <= atual; s = maisDias(s, 7)) {
    const lista = porSemana.get(s) ?? [];
    const kmSemana = somaKm(lista);
    const anterior = somaKm(porSemana.get(maisDias(s, -7)) ?? []);
    const leves = lista.filter((c) => c.tipo === "LEVE");
    const kmLeves = somaKm(leves);
    const dores = lista.flatMap((c) => [c.dorNivel, c.dorDiaSeguinte]).filter((d) => d != null);
    semanas.push({
      inicio: s, corridas: lista.length, km: Math.round(kmSemana * 100) / 100,
      duracaoSeg: lista.reduce((t, c) => t + c.duracaoSeg, 0),
      paceLeveSeg: kmLeves > 0 ? Math.round(leves.reduce((t, c) => t + c.duracaoSeg, 0) / kmLeves) : null,
      maiorDistanciaKm: lista.length ? Math.max(...lista.map((c) => c.distanciaKm)) : null,
      variacaoPercentual: anterior > 0 ? Math.round((kmSemana - anterior) / anterior * 100) : null,
      dorMaxima: dores.length ? Math.max(...dores) : null,
    });
  }
  return semanas;
}

const NOMES_DOR = { TORNOZELO: "tornozelo", JOELHO: "joelho" };
const diaMes = (iso) => `${iso.slice(8, 10)}/${iso.slice(5, 7)}`;

// A regra da dor, como no ResumoDeCorridas
function alertasDeCorrida(corridas, semanas, hoje) {
  const alertas = [];
  const recente = corridas.find((c) => c.data >= maisDias(hoje, -13) && (c.dorNivel != null || c.dorDiaSeguinte != null));
  if (recente) {
    const { dorNivel: durante, dorDiaSeguinte: depois } = recente;
    if (depois != null && (depois > 3 || (durante != null && depois > durante))) {
      const comparacao = durante != null && depois > durante ? `, pior que durante a corrida (${durante}/10)` : "";
      alertas.push({ tipo: "DOR_DIA_SEGUINTE", corridaId: recente.id, mensagem: `No dia seguinte à corrida de ${diaMes(recente.data)}, a dor foi ${depois}/10${comparacao}. Pela regra da dor, volte ao volume da semana anterior antes de avançar.` });
    } else if (durante != null && durante > 3) {
      const locais = recente.dorLocais.map((l) => NOMES_DOR[l] ?? recente.dorOutroLocal ?? "outro local");
      alertas.push({ tipo: "DOR_ALTA", corridaId: recente.id, mensagem: `Dor ${durante}/10${locais.length ? ` (${locais.join(" e ")})` : ""} na corrida de ${diaMes(recente.data)}. Acima de 3, a regra da dor é voltar ao volume da semana anterior.` });
    }
  }
  let consideradas = semanas;
  if (consideradas.at(-1)?.corridas === 0) consideradas = consideradas.slice(0, -1);
  const [a, b, c] = consideradas.slice(-3).map((s) => s.dorMaxima);
  if (consideradas.length >= 3 && a != null && b != null && c != null && a < b && b < c) {
    alertas.push({ tipo: "DOR_SUBINDO", corridaId: null, mensagem: `A dor subiu duas semanas seguidas (${a} → ${b} → ${c}). Pare de aumentar o volume e procure uma avaliação com fisioterapeuta.` });
  }
  return alertas;
}

// As corridas do plano ativo marcadas pra hoje, feitas ou não (CorridaService.corridasDeHoje)
function corridasDeHoje() {
  const hoje = isoLocal(new Date());
  const plano = planoAtivo();
  const corridas = plano ? planoParaResposta(plano, hoje).semanas.flatMap((s) => s.corridas).filter((c) => c.data === hoje) : [];
  return ok({ data: hoje, corridas });
}

function painelDeCorrida() {
  const hoje = isoLocal(new Date());
  const corridas = [...db.corridas].sort((a, b) => (a.data === b.data ? b.id - a.id : a.data < b.data ? 1 : -1));
  const semanas = semanasDeCorrida(corridas, hoje);
  const plano = planoAtivo();
  return ok({
    aluno: { id: db.usuario.id, nome: db.usuario.nome }, hoje,
    plano: plano && planoParaResposta(plano, hoje), semanas,
    alertas: alertasDeCorrida(corridas, semanas, hoje),
    corridas: corridas.map(corridaParaResposta),
  });
}

function erroDaCorrida(body, atual) {
  if (!body?.data) return "Informe a data da corrida.";
  if (body.data > isoLocal(new Date())) return "A data da corrida não pode ser no futuro.";
  if (!body.tipo) return "Escolha o tipo da corrida.";
  if (!body.local) return "Escolha onde foi a corrida.";
  if (body.distanciaKm == null) return "Informe a distância.";
  if (body.distanciaKm < 0.1 || body.distanciaKm > 100) return "A distância vai de 0,1 a 100 km.";
  if (body.duracaoSeg == null) return "Informe o tempo.";
  if (body.duracaoSeg < 60 || body.duracaoSeg > 36000) return "O tempo vai de 1 minuto a 10 horas.";
  const pace = body.duracaoSeg / body.distanciaKm;
  if (pace < 150 || pace > 1200) return "O pace ficou fora do normal (entre 2:30 e 20:00 por km). Confira a distância e o tempo.";
  if (body.previstaId != null && body.previstaId !== atual?.previstaId) {
    if (!planoAtivo()?.corridas.some((c) => c.id === body.previstaId)) return "Essa corrida não está mais no plano. Recarregue a página.";
    if (db.corridas.some((c) => c.previstaId === body.previstaId && c !== atual)) return "Essa corrida do plano já foi registrada. Corrija o registro dela.";
  }
  return null;
}

function gravarCorrida(body, atual) {
  const erro = erroDaCorrida(body, atual);
  if (erro) return badRequest(erro);
  const comDor = (body.dorNivel ?? 0) > 0;
  const corrida = atual ?? { id: id() };
  Object.assign(corrida, {
    previstaId: body.previstaId ?? null, data: body.data, tipo: body.tipo, local: body.local,
    distanciaKm: body.distanciaKm, duracaoSeg: body.duracaoSeg, esforco: body.esforco ?? null,
    dorNivel: body.dorNivel ?? null, dorLocais: comDor ? [...new Set(body.dorLocais ?? [])] : [],
    dorOutroLocal: comDor && body.dorLocais?.includes("OUTRO") ? body.dorOutroLocal?.trim() || null : null,
    dorDiaSeguinte: body.dorDiaSeguinte ?? null, observacao: body.observacao?.trim() || null,
  });
  if (!atual) db.corridas.push(corrida);
  save();
  return atual ? ok(corridaParaResposta(corrida)) : created(corridaParaResposta(corrida));
}

function erroDoPlano(body) {
  if (!body?.nome?.trim()) return "Dê um nome ao plano.";
  if (!body.dataInicio) return "Informe a data de início.";
  if (!body.semanas?.length || body.semanas.length > 52) return "O plano tem de 1 a 52 semanas.";
  if (!body.semanas.some((s) => s.corridas?.length)) return "Coloque pelo menos uma corrida no plano.";
  for (const c of body.semanas.flatMap((s) => s.corridas ?? [])) {
    if (!c.tipo) return "Escolha o tipo de cada corrida.";
    if (c.diaSemana && !DIAS_JAVA.includes(c.diaSemana)) return "Requisição inválida. Confira os dados enviados.";
    if (c.duracaoMin == null && c.distanciaKm == null && !c.descricao?.trim()) return "Em cada corrida, informe o tempo, a distância ou uma descrição.";
    if (c.paceDeSeg != null && c.paceAteSeg != null && c.paceDeSeg > c.paceAteSeg) return "No pace, o primeiro valor é o mais rápido (o menor), ex.: de 6:00 a 6:30.";
  }
  return null;
}

function salvarPlanoDeCorrida(body) {
  const erro = erroDoPlano(body);
  if (erro) return badRequest(erro);
  const existente = planoAtivo();
  const plano = existente ?? { id: id(), ativo: true, corridas: [] };
  const antigas = new Set(plano.corridas.map((c) => c.id));
  plano.nome = body.nome.trim();
  plano.objetivo = body.objetivo?.trim() || null;
  plano.dataInicio = segundaDaSemana(body.dataInicio);
  plano.semanas = body.semanas.length;
  // Na semana, as corridas ficam na ordem dos dias (segunda primeiro) e as sem dia no fim, como o
  // PlanoCorrida.ORDEM_NA_SEMANA. O sort do JavaScript é estável: empate fica na ordem em que veio.
  const posicaoDoDia = (dia) => (dia ? (DIAS_JAVA.indexOf(dia) + 6) % 7 : 7);
  plano.corridas = body.semanas.flatMap((s, i) => [...(s.corridas ?? [])]
    .sort((a, b) => posicaoDoDia(a.diaSemana) - posicaoDoDia(b.diaSemana))
    .map((c, j) => ({
      id: c.id != null && antigas.has(c.id) ? c.id : id(), semana: i + 1, ordem: j + 1,
      diaSemana: c.diaSemana || null, tipo: c.tipo,
      duracaoMin: c.duracaoMin ?? null, distanciaKm: c.distanciaKm ?? null, paceDeSeg: c.paceDeSeg ?? null,
      paceAteSeg: c.paceAteSeg ?? null, descricao: c.descricao?.trim() || null,
    })));
  // Corrida feita que apontava pra uma prevista que saiu do plano perde a ligação (on delete set null)
  const ficaram = new Set(plano.corridas.map((c) => c.id));
  for (const c of db.corridas) if (antigas.has(c.previstaId) && !ficaram.has(c.previstaId)) c.previstaId = null;
  if (!existente) db.planosCorrida.push(plano);
  save();
  const resposta = planoParaResposta(plano, isoLocal(new Date()));
  return existente ? ok(resposta) : created(resposta);
}

function encerrarPlanoDeCorrida() {
  const plano = planoAtivo();
  if (!plano) return notFound("Esse aluno não tem plano de corrida.");
  plano.ativo = false;
  save();
  return noContent();
}

function resumo(sessao) {
  return {
    id: sessao.id,
    aluno: { id: db.usuario.id, nome: db.usuario.nome },
    letra: sessao.letra,
    treino: sessao.treino,
    data: sessao.data,
    registradaEm: sessao.registradaEm,
    observacao: sessao.observacao,
    dor: sessao.dor,
    cardios: sessao.cardios,
    mudancasDeCarga: mudancasDeCarga(sessao.series),
  };
}

// Exercícios em que o aluno usou uma carga diferente da prevista naquele dia, pra mais ou pra menos (MudancasDeCarga)
function mudancasDeCarga(series) {
  const porExercicio = new Map();
  for (const s of series.filter((s) => s.tipo === TR && s.previstoCarga != null)) {
    if (!porExercicio.has(s.exercicioId)) porExercicio.set(s.exercicioId, []);
    porExercicio.get(s.exercicioId).push(s);
  }
  const lista = [];
  for (const feitas of porExercicio.values()) {
    const de = Math.max(...feitas.map((s) => s.previstoCarga));
    const para = Math.max(...feitas.map((s) => s.carga));
    if (para !== de) lista.push({ exercicio: feitas[0].nome, cargaPorHalter: !!feitas[0].cargaPorHalter, de, para });
  }
  return lista;
}

// ---------- Validações da professora (mensagens iguais às do backend) ----------

function erroDaRotina(body, criando) {
  if (!body?.nome?.trim()) return "Dê um nome pra rotina.";
  if (!body.objetivo) return "Escolha o objetivo.";
  if (!body.dificuldade) return "Escolha a dificuldade.";
  if (criando && !body.tipoDivisao) return "Escolha a divisão dos treinos.";
  if (body.tipoDivisao === "SEQUENCIA" && !body.treinosPorSemana) return "Informe quantos treinos por semana.";
  return null;
}

function erroDoTreino(body, rotina, treinoAtual) {
  if (!body?.nome?.trim()) return "Dê um nome pro treino.";
  if (!body.exercicios?.length) return "Adicione pelo menos um exercício.";
  for (const e of body.exercicios) {
    if (!db.catalogo.some((c) => c.id === e.exercicioId)) return "Um dos exercícios não existe mais no catálogo. Recarregue a página.";
    if (!e.series?.length) return "Cada exercício precisa de pelo menos uma série.";
    for (const s of e.series) {
      if (s.repsMin == null || s.repsMax == null) return "Informe as repetições de todas as séries.";
      if (s.repsMin > s.repsMax) return "O mínimo de repetições não pode ser maior que o máximo.";
      if (s.carga != null && s.carga < 0) return "A carga não pode ser negativa.";
    }
  }
  for (const c of body.cardios ?? []) {
    if (!c.momento) return "Escolha se o cardio é antes ou depois da musculação.";
    if (!c.tipo) return "Escolha o tipo de cardio.";
    if (!c.minutos) return "No cardio, informe o tempo.";
    if (c.inclinacao != null && c.inclinacao > 30) return "A inclinação pode ser de no máximo 30%.";
  }
  if (rotina.tipoDivisao === "DIA_DA_SEMANA") {
    if (!body.diaSemana) return "Escolha o dia da semana do treino.";
    const ocupado = rotina.treinos.some((t) => t !== treinoAtual && t.diaSemana === body.diaSemana);
    if (ocupado) {
      const nomes = { MONDAY: "na segunda-feira", TUESDAY: "na terça-feira", WEDNESDAY: "na quarta-feira", THURSDAY: "na quinta-feira", FRIDAY: "na sexta-feira", SATURDAY: "no sábado", SUNDAY: "no domingo" };
      return `Já existe um treino ${nomes[body.diaSemana]}.`;
    }
  }
  return null;
}

function montarCardios(body) {
  return (body.cardios ?? []).map((c) => ({
    momento: c.momento, tipo: c.tipo, minutos: c.minutos,
    velocidadeKmh: c.velocidadeKmh ?? null, inclinacao: c.inclinacao ?? null, nivel: c.nivel ?? null,
    distanciaKm: c.distanciaKm ?? null, observacao: c.observacao?.trim() || null,
  }));
}

// Exercício e série que já existem (mesmo id) continuam com o mesmo id; sem id, ou com id
// que não é deste treino, entram como novos (no backend: Treino.editarExercicios)
function montarExercicios(body, atuais = []) {
  const exerciciosAtuais = new Map(atuais.map((e) => [e.id, e]));
  return body.exercicios.map((e) => {
    let atual = e.id != null ? exerciciosAtuais.get(e.id) : null;
    exerciciosAtuais.delete(e.id);
    if (atual && atual.exercicio.id !== e.exercicioId) atual = null; // trocou o exercício do catálogo
    const seriesAtuais = new Map((atual?.series ?? []).map((s) => [s.id, s]));
    return {
      id: atual ? atual.id : id(),
      exercicio: db.catalogo.find((c) => c.id === e.exercicioId),
      descansoSegundos: e.descansoSegundos ?? null,
      observacao: e.observacao?.trim() || null,
      series: e.series.map((s, i) => {
        const mesma = s.id != null && seriesAtuais.has(s.id);
        seriesAtuais.delete(s.id);
        return {
          id: mesma ? s.id : id(), ordem: i + 1, tipo: s.tipo, repsMin: s.repsMin, repsMax: s.repsMax,
          carga: s.carga ?? null, sobraAlvo: s.sobraAlvo ?? null,
        };
      }),
    };
  });
}

function proximaLetra(rotina) {
  if (!rotina.treinos.length) return "A";
  const maior = rotina.treinos.map((t) => t.letra).sort().at(-1);
  return maior === "Z" ? null : String.fromCharCode(maior.charCodeAt(0) + 1);
}

function rotinaResponse(r) {
  const proximo = r.ativa ? proximoTreino(r) : null;
  return {
    id: r.id, nome: r.nome, objetivo: r.objetivo, dificuldade: r.dificuldade, tipoDivisao: r.tipoDivisao,
    treinosPorSemana: r.treinosPorSemana, metaSemanal: metaSemanal(r), orientacoes: r.orientacoes,
    ativa: r.ativa, dataInicio: r.dataInicio, aluno: { id: db.usuario.id, nome: db.usuario.nome },
    treinos: r.treinos.map((t) => ({
      id: t.id, letra: t.letra, nome: t.nome, diaSemana: t.diaSemana,
      totalExercicios: t.exercicios.length, totalSeries: contarSeries(t),
      ultimaData: ultimaDataDoTreino(t.id), proximo: t === proximo,
    })),
  };
}

const alunoNaoEncontrado = (alunoId) => (alunoId === db.usuario.id ? null : notFound("Aluno não encontrado."));

// ---------- Rotas ----------

const routes = [
  // No mock qualquer senha entra. O login "professora" entra como professora;
  // qualquer outro, como o aluno de exemplo.
  ["POST", /^\/login$/, (_m, body) => {
    const professora = String(body?.login ?? "").trim().toLowerCase() === "professora";
    const usuario = professora ? PROFESSORA : eu();
    guardarSessao(usuario.perfis[0]);
    return ok(usuario);
  }],

  ["POST", /^\/logout$/, () => {
    guardarSessao(null);
    return noContent();
  }],

  ["GET", /^\/me$/, () => ok(usuarioLogado())],

  // ----- Aluno -----

  ["GET", /^\/aluno\/inicio$/, () => {
    const rotina = rotinaAtiva();
    if (!rotina) return notFound("Você ainda não tem uma rotina. Peça pra sua professora montar uma.");
    const treino = proximoTreino(rotina);
    if (!treino) return notFound("Sua rotina ainda não tem treinos. Assim que a professora montar, eles aparecem aqui.");
    const ultima = sessoesDaRotina(rotina).at(-1);
    return ok({
      proximoTreino: {
        id: treino.id, letra: treino.letra, nome: treino.nome,
        totalExercicios: treino.exercicios.length, totalSeries: contarSeries(treino),
        diaSemana: treino.diaSemana ?? null,
      },
      treinouHoje: db.sessoes.some((s) => s.data === isoLocal(new Date())),
      ultimoFeito: ultima ? { letra: ultima.letra, nome: ultima.treino, data: ultima.data } : null,
      semana: semana(rotina),
      rotina: {
        id: rotina.id, nome: rotina.nome, objetivo: rotina.objetivo, tipoDivisao: rotina.tipoDivisao,
        orientacoes: rotina.orientacoes,
        treinos: rotina.treinos.map((t) => ({
          id: t.id, letra: t.letra, nome: t.nome, totalExercicios: t.exercicios.length,
          ultimaData: ultimaDataDoTreino(t.id), proximo: t === treino,
        })),
      },
    });
  }],

  ["GET", /^\/aluno\/treinos\/(\d+)\/execucao$/, (m) => {
    const achado = acharTreino(Number(m[1]));
    if (!achado || !achado.rotina.ativa) return notFound("Treino não encontrado.");
    const { treino } = achado;
    return ok({
      id: treino.id, letra: treino.letra, nome: treino.nome,
      exercicios: treino.exercicios.map((e, i) => ({
        id: e.id,
        ordem: i + 1,
        nome: e.exercicio.nome,
        grupoMuscular: e.exercicio.grupoMuscular,
        cargaPorHalter: e.exercicio.cargaPorHalter,
        porTempo: porTempo(e.exercicio.id),
        descansoSegundos: e.descansoSegundos,
        observacao: e.observacao,
        ultimaExecucao: ultimaExecucao(e.exercicio.id),
        series: e.series,
      })),
      cardios: treino.cardios ?? [],
    });
  }],

  ["POST", /^\/aluno\/sessoes$/, (_m, body) => {
    const achado = acharTreino(body?.treinoId);
    if (!achado || !achado.rotina.ativa) return badRequest("Treino inválido.");
    if (!body.series?.length && !body.cardios?.length) return badRequest("Registre pelo menos uma série ou um cardio.");
    const validas = new Set(achado.treino.exercicios.flatMap((e) => e.series.map((s) => s.id)));
    if ((body.series ?? []).some((s) => !validas.has(s.seriePrevistaId))) {
      return badRequest("Uma das séries não é deste treino. Recarregue a página.");
    }
    const sessao = registrar(body);
    save();
    return created({ id: sessao.id });
  }],

  // Histórico: do mais novo pro mais antigo, 20 por página
  ["GET", /^\/aluno\/sessoes(?:\?pagina=(-?\d+))?$/, (m) => {
    const pagina = Number(m[1] ?? 0);
    if (pagina < 0) return badRequest("Página inválida.");
    const todas = sessoesOrdenadas().reverse();
    const inicio = pagina * TAMANHO_DA_PAGINA;
    return ok({
      sessoes: todas.slice(inicio, inicio + TAMANHO_DA_PAGINA).map(itemDoHistorico),
      pagina,
      temMais: todas.length > inicio + TAMANHO_DA_PAGINA,
    });
  }],

  ["GET", /^\/aluno\/sessoes\/(\d+)$/, (m) => {
    const sessao = db.sessoes.find((s) => s.id === Number(m[1]));
    return sessao ? ok(detalheDoHistorico(sessao)) : notFound("Treino não encontrado no seu histórico.");
  }],

  ["PUT", /^\/aluno\/sessoes\/(\d+)$/, (m, body) => {
    const sessao = db.sessoes.find((s) => s.id === Number(m[1]));
    return sessao ? corrigirSessao(sessao, body) : notFound("Treino não encontrado no seu histórico.");
  }],

  ["DELETE", /^\/aluno\/sessoes\/(\d+)$/, (m) => {
    const sessao = db.sessoes.find((s) => s.id === Number(m[1]));
    if (!sessao) return notFound("Treino não encontrado no seu histórico.");
    for (const feita of sessao.series) trocarCargaDoUltimoTreino(sessao, feita, feita.previstoCarga);
    db.sessoes = db.sessoes.filter((s) => s !== sessao);
    save();
    return noContent();
  }],

  // Peso e medidas: da mais nova pra mais antiga; uma por dia (PUT cria ou substitui)
  ["GET", /^\/aluno\/medidas$/, () => listarMedidas()],

  ["PUT", /^\/aluno\/medidas\/(\d{4}-\d{2}-\d{2})$/, (m, body) => registrarMedida(m[1], body)],

  ["DELETE", /^\/aluno\/medidas\/(\d{4}-\d{2}-\d{2})$/, (m) => excluirMedida(m[1])],

  // Corrida: o painel (plano, semanas, alertas e corridas) e o registro do aluno
  ["GET", /^\/aluno\/corridas$/, () => painelDeCorrida()],
  ["GET", /^\/aluno\/corridas\/hoje$/, () => corridasDeHoje()],
  ["POST", /^\/aluno\/corridas$/, (m, body) => gravarCorrida(body, null)],
  ["PUT", /^\/aluno\/corridas\/(\d+)$/, (m, body) => {
    const corrida = db.corridas.find((c) => c.id === Number(m[1]));
    return corrida ? gravarCorrida(body, corrida) : notFound("Corrida não encontrada.");
  }],
  ["DELETE", /^\/aluno\/corridas\/(\d+)$/, (m) => {
    if (!db.corridas.some((c) => c.id === Number(m[1]))) return notFound("Corrida não encontrada.");
    db.corridas = db.corridas.filter((c) => c.id !== Number(m[1]));
    save();
    return noContent();
  }],

  // ----- Professora -----

  ["GET", /^\/professor\/inicio$/, () => ok({
    totalAlunos: 1,
    ultimosTreinos: [...db.sessoes]
      .sort((a, b) => (a.registradaEm === b.registradaEm ? b.id - a.id : a.registradaEm < b.registradaEm ? 1 : -1))
      .slice(0, 10)
      .map(resumo),
  })],

  ["GET", /^\/professor\/alunos$/, () => ok([{
    id: db.usuario.id,
    nome: db.usuario.nome,
    rotina: rotinaAtiva()?.nome ?? null,
    ultimoTreino: sessoesOrdenadas().at(-1)?.data ?? null,
  }])],

  ["GET", /^\/aluno\/estatisticas(?:\?periodo=(\w+))?$/, (m) => estatisticas(m[1])],
  ["GET", /^\/aluno\/estatisticas\/exercicios\/(\d+)(?:\?periodo=(\w+))?$/, (m) => evolucaoDoExercicio(Number(m[1]), m[2])],

  ["GET", /^\/professor\/alunos\/(\d+)\/estatisticas(?:\?periodo=(\w+))?$/, (m) =>
    alunoNaoEncontrado(Number(m[1])) ?? estatisticas(m[2])],
  ["GET", /^\/professor\/alunos\/(\d+)\/estatisticas\/exercicios\/(\d+)(?:\?periodo=(\w+))?$/, (m) =>
    alunoNaoEncontrado(Number(m[1])) ?? evolucaoDoExercicio(Number(m[2]), m[3])],

  ["GET", /^\/professor\/alunos\/(\d+)$/, (m) => {
    const erro = alunoNaoEncontrado(Number(m[1]));
    if (erro) return erro;
    const r = rotinaAtiva();
    const proximo = r ? proximoTreino(r) : null;
    const ultima = sessoesOrdenadas().at(-1);
    return ok({
      id: db.usuario.id,
      nome: db.usuario.nome,
      anotacoes: db.usuario.anotacoes,
      rotina: r && {
        id: r.id, nome: r.nome, objetivo: r.objetivo, dificuldade: r.dificuldade, tipoDivisao: r.tipoDivisao,
        metaSemanal: metaSemanal(r), letras: r.treinos.map((t) => t.letra),
        proximoTreino: proximo && { letra: proximo.letra, nome: proximo.nome },
      },
      semana: r ? semana(r) : null,
      ultimoTreino: ultima ? resumo(ultima) : null,
    });
  }],

  // Peso e medidas do aluno pela professora: as mesmas medições do /aluno/medidas
  ["GET", /^\/professor\/alunos\/(\d+)\/medidas$/, (m) =>
    alunoNaoEncontrado(Number(m[1])) ?? listarMedidas()],

  ["PUT", /^\/professor\/alunos\/(\d+)\/medidas\/(\d{4}-\d{2}-\d{2})$/, (m, body) =>
    alunoNaoEncontrado(Number(m[1])) ?? registrarMedida(m[2], body)],

  ["DELETE", /^\/professor\/alunos\/(\d+)\/medidas\/(\d{4}-\d{2}-\d{2})$/, (m) =>
    alunoNaoEncontrado(Number(m[1])) ?? excluirMedida(m[2])],

  // Corrida do aluno pela professora: o mesmo painel, e o plano (criar, editar, encerrar)
  ["GET", /^\/professor\/alunos\/(\d+)\/corridas$/, (m) => alunoNaoEncontrado(Number(m[1])) ?? painelDeCorrida()],
  ["PUT", /^\/professor\/alunos\/(\d+)\/plano-corrida$/, (m, body) =>
    alunoNaoEncontrado(Number(m[1])) ?? salvarPlanoDeCorrida(body)],
  ["DELETE", /^\/professor\/alunos\/(\d+)\/plano-corrida$/, (m) =>
    alunoNaoEncontrado(Number(m[1])) ?? encerrarPlanoDeCorrida()],

  ["PUT", /^\/professor\/alunos\/(\d+)\/anotacoes$/, (m, body) => {
    const erro = alunoNaoEncontrado(Number(m[1]));
    if (erro) return erro;
    if ((body?.anotacoes ?? "").length > 2000) return badRequest("As anotações podem ter no máximo 2000 caracteres.");
    db.usuario.anotacoes = body?.anotacoes?.trim() || null;
    save();
    return noContent();
  }],

  ["POST", /^\/professor\/alunos\/(\d+)\/rotinas$/, (m, body) => {
    const erro = alunoNaoEncontrado(Number(m[1])) ?? (erroDaRotina(body, true) && badRequest(erroDaRotina(body, true)));
    if (erro) return erro;
    for (const r of db.rotinas) r.ativa = false; // o aluno tem uma rotina ativa por vez
    const rotina = {
      id: id(), nome: body.nome.trim(), objetivo: body.objetivo, dificuldade: body.dificuldade,
      tipoDivisao: body.tipoDivisao, ativa: true, dataInicio: isoLocal(new Date()),
      treinosPorSemana: body.treinosPorSemana ?? (body.tipoDivisao === "SEQUENCIA" ? 3 : 1),
      orientacoes: body.orientacoes?.trim() || null, treinos: [],
    };
    db.rotinas.push(rotina);
    save();
    return created({ id: rotina.id });
  }],

  ["GET", /^\/professor\/rotinas\/(\d+)$/, (m) => {
    const rotina = acharRotina(Number(m[1]));
    return rotina ? ok(rotinaResponse(rotina)) : notFound("Rotina não encontrada.");
  }],

  ["PUT", /^\/professor\/rotinas\/(\d+)$/, (m, body) => {
    const rotina = acharRotina(Number(m[1]));
    if (!rotina) return notFound("Rotina não encontrada.");
    const dados = { ...body, tipoDivisao: body?.tipoDivisao ?? rotina.tipoDivisao };
    const erro = erroDaRotina(dados, false);
    if (erro) return badRequest(erro);
    if (dados.tipoDivisao !== rotina.tipoDivisao) {
      return badRequest("A divisão de uma rotina não muda depois de criada. Pra trocar, crie uma rotina nova.");
    }
    Object.assign(rotina, {
      nome: dados.nome.trim(), objetivo: dados.objetivo, dificuldade: dados.dificuldade,
      treinosPorSemana: dados.treinosPorSemana ?? rotina.treinosPorSemana,
      orientacoes: dados.orientacoes?.trim() || null,
    });
    save();
    return noContent();
  }],

  ["POST", /^\/professor\/rotinas\/(\d+)\/treinos$/, (m, body) => {
    const rotina = acharRotina(Number(m[1]));
    if (!rotina) return notFound("Rotina não encontrada.");
    const letra = proximaLetra(rotina);
    if (!letra) return badRequest("A rotina já tem o máximo de 26 treinos.");
    const erro = erroDoTreino(body, rotina, null);
    if (erro) return badRequest(erro);
    const treino = {
      id: id(), letra, nome: body.nome.trim(),
      diaSemana: rotina.tipoDivisao === "DIA_DA_SEMANA" ? body.diaSemana : null,
      exercicios: montarExercicios(body),
      cardios: montarCardios(body),
    };
    rotina.treinos.push(treino);
    save();
    return created({ id: treino.id });
  }],

  ["GET", /^\/professor\/treinos\/(\d+)$/, (m) => {
    const achado = acharTreino(Number(m[1]));
    if (!achado) return notFound("Treino não encontrado.");
    const { rotina, treino } = achado;
    return ok({
      id: treino.id, letra: treino.letra, nome: treino.nome, diaSemana: treino.diaSemana,
      rotina: {
        id: rotina.id, nome: rotina.nome, tipoDivisao: rotina.tipoDivisao,
        aluno: { id: db.usuario.id, nome: db.usuario.nome },
        diasOcupados: rotina.treinos.filter((t) => t !== treino && t.diaSemana).map((t) => t.diaSemana),
      },
      exercicios: treino.exercicios.map((e) => ({
        id: e.id,
        exercicio: e.exercicio,
        descansoSegundos: e.descansoSegundos,
        observacao: e.observacao,
        series: e.series.map(({ id, tipo, repsMin, repsMax, carga, sobraAlvo }) => ({ id, tipo, repsMin, repsMax, carga, sobraAlvo })),
      })),
      cardios: treino.cardios ?? [],
    });
  }],

  ["PUT", /^\/professor\/treinos\/(\d+)$/, (m, body) => {
    const achado = acharTreino(Number(m[1]));
    if (!achado) return notFound("Treino não encontrado.");
    const { rotina, treino } = achado;
    const erro = erroDoTreino(body, rotina, treino);
    if (erro) return badRequest(erro);
    treino.nome = body.nome.trim();
    treino.diaSemana = rotina.tipoDivisao === "DIA_DA_SEMANA" ? body.diaSemana : null;
    treino.exercicios = montarExercicios(body, treino.exercicios);
    treino.cardios = montarCardios(body);
    save();
    return noContent();
  }],

  ["DELETE", /^\/professor\/treinos\/(\d+)$/, (m) => {
    const achado = acharTreino(Number(m[1]));
    if (!achado) return notFound("Treino não encontrado.");
    if (db.sessoes.some((s) => s.treinoId === achado.treino.id)) {
      return badRequest("Esse treino já foi feito pelo aluno e faz parte do histórico. Edite em vez de remover.");
    }
    achado.rotina.treinos = achado.rotina.treinos.filter((t) => t !== achado.treino);
    save();
    return noContent();
  }],

  ["GET", /^\/professor\/exercicios$/, () => ok(
    [...db.catalogo].sort((a, b) => a.grupoMuscular.localeCompare(b.grupoMuscular, "pt-BR") || a.nome.localeCompare(b.nome, "pt-BR")),
  )],

  ["POST", /^\/professor\/exercicios$/, (_m, body) => {
    const nome = body?.nome?.trim();
    const grupoMuscular = body?.grupoMuscular?.trim();
    if (!nome) return badRequest("Dê um nome pro exercício.");
    if (!grupoMuscular) return badRequest("Informe o grupo muscular.");
    if (db.catalogo.some((c) => c.nome.toLowerCase() === nome.toLowerCase())) {
      return badRequest("Já existe um exercício com esse nome no catálogo.");
    }
    const exercicio = { id: id(), nome, grupoMuscular, cargaPorHalter: !!body.cargaPorHalter, porTempo: !!body.porTempo };
    db.catalogo.push(exercicio);
    save();
    return created(exercicio);
  }],

  // Corrige um exercício do catálogo. Os treinos guardam uma cópia do exercício: atualiza todas
  ["PUT", /^\/professor\/exercicios\/(\d+)$/, (m, body) => {
    const exercicio = db.catalogo.find((c) => c.id === Number(m[1]));
    if (!exercicio) return notFound("Exercício não encontrado.");
    const nome = body?.nome?.trim();
    const grupoMuscular = body?.grupoMuscular?.trim();
    if (!nome) return badRequest("Dê um nome pro exercício.");
    if (!grupoMuscular) return badRequest("Informe o grupo muscular.");
    if (db.catalogo.some((c) => c !== exercicio && c.nome.toLowerCase() === nome.toLowerCase())) {
      return badRequest("Já existe um exercício com esse nome no catálogo.");
    }
    Object.assign(exercicio, { nome, grupoMuscular, cargaPorHalter: !!body.cargaPorHalter, porTempo: !!body.porTempo });
    for (const e of db.rotinas.flatMap((r) => r.treinos).flatMap((t) => t.exercicios)) {
      if (e.exercicio.id === exercicio.id) e.exercicio = { ...exercicio };
    }
    // O histórico mostra o nome de agora, como no backend
    for (const s of db.sessoes.flatMap((x) => x.series)) {
      if (s.exercicioId === exercicio.id) Object.assign(s, { nome, cargaPorHalter: exercicio.cargaPorHalter });
    }
    save();
    return ok(exercicio);
  }],
];

function ok(body) { return { status: 200, body: structuredClone(body) }; }
function created(body) { return { status: 201, body: structuredClone(body) }; }
function noContent() { return { status: 204, body: null }; }
function notFound(mensagem) { return { status: 404, body: { mensagem } }; }
function badRequest(mensagem) { return { status: 400, body: { mensagem } }; }

function unauthorized() { return { status: 401, body: { mensagem: "Faça login para continuar." } }; }
function forbidden() { return { status: 403, body: { mensagem: "Você não tem acesso a esta área." } }; }

// Mesmas regras de acesso do SecurityConfig do backend
function bloqueio(method, path) {
  if (method === "POST" && (path === "/login" || path === "/logout")) return null;
  const usuario = usuarioLogado();
  if (!usuario) return unauthorized();
  if (path.startsWith("/aluno/") && !usuario.perfis.includes("ALUNO")) return forbidden();
  if (path.startsWith("/professor/") && !usuario.perfis.includes("PROFESSOR")) return forbidden();
  return null;
}

export function handle(method, path, body) {
  const bloqueado = bloqueio(method, path);
  if (bloqueado) return bloqueado;
  for (const [m, pattern, fn] of routes) {
    const match = method === m && path.match(pattern);
    if (match) return fn(match, body);
  }
  return notFound(`Rota não existe no mock: ${method} ${path}`);
}
