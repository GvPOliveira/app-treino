// "Backend de mentira" pro GitHub Pages.
// Responde as mesmas rotas e no mesmo formato que a API real vai responder
// (ver API.md na raiz do repositório). Os dados ficam no localStorage do
// navegador, então o que você registra continua lá ao recarregar a página.
// Pra voltar aos dados iniciais: abra qualquer página com ?mock-reset=1.

const STORAGE_KEY = "app-treino:mock-db:v1";
const SESSAO_KEY = "app-treino:mock-sessao"; // perfil de quem "entrou": ALUNO ou PROFESSOR

// ---------- Datas (sempre no fuso local, nunca toISOString) ----------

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

function startOfWeek(date) {
  const d = new Date(date);
  const diff = (d.getDay() + 6) % 7; // segunda = 0
  d.setDate(d.getDate() - diff);
  return d;
}

// ---------- Dados iniciais ----------

let nextId = 1000;
const id = () => nextId++;

function ex(nome, grupoMuscular, equipamento, descansoSegundos, observacao, series) {
  return {
    id: id(),
    exercicio: { id: id(), nome, grupoMuscular, cargaPorHalter: equipamento === "HALTERES" },
    descansoSegundos,
    observacao,
    series: series.map(([tipo, repsMin, repsMax, carga, sobraAlvo], i) => ({
      id: id(), ordem: i + 1, tipo, repsMin, repsMax, carga, sobraAlvo,
    })),
  };
}

const AQ = "AQUECIMENTO";
const TR = "TRABALHO";

function seed() {
  nextId = 1000;
  const treinoA = {
    id: 1, letra: "A", nome: "Treino A: pernas",
    exercicios: [
      ex("Agachamento livre", "Pernas", "BARRA", 120, "", [[AQ, 10, 12, 20, null], [TR, 8, 10, 50, 2], [TR, 8, 10, 50, 2], [TR, 8, 10, 50, 2]]),
      ex("Leg press 45°", "Pernas", "MAQUINA", 90, "", [[TR, 10, 12, 120, 2], [TR, 10, 12, 120, 2], [TR, 10, 12, 120, 2]]),
      ex("Cadeira extensora", "Pernas", "MAQUINA", 60, "", [[TR, 12, 15, 35, 1], [TR, 12, 15, 35, 1]]),
      ex("Mesa flexora", "Pernas", "MAQUINA", 60, "", [[TR, 10, 12, 30, 1], [TR, 10, 12, 30, 1]]),
      ex("Panturrilha em pé", "Pernas", "MAQUINA", 45, "", [[TR, 12, 15, 40, null], [TR, 12, 15, 40, null]]),
    ],
  };
  const treinoB = {
    id: 2, letra: "B", nome: "Treino B: peito e tríceps",
    exercicios: [
      ex("Supino reto com barra", "Peito", "BARRA", 90, "Se bater 10 em todas, sobe 2 kg",
        [[AQ, 12, 15, 20, null], [AQ, 8, 10, 30, null], [TR, 8, 10, 40, 2], [TR, 8, 10, 40, 2]]),
      ex("Crucifixo com halteres", "Peito", "HALTERES", 60, "Desce em 3 segundos",
        [[TR, 10, 12, 12, 2], [TR, 10, 12, 12, 2], [TR, 10, 12, 12, 2]]),
      ex("Tríceps na polia com corda", "Tríceps", "POLIA", 60, "",
        [[AQ, 12, 15, 10, null], [TR, 10, 12, 20, 1], [TR, 10, 12, 20, 1]]),
    ],
  };
  const treinoC = {
    id: 3, letra: "C", nome: "Treino C: costas e bíceps",
    exercicios: [
      ex("Puxada frontal", "Costas", "POLIA", 90, "", [[TR, 8, 10, 45, 2], [TR, 8, 10, 45, 2], [TR, 8, 10, 45, 2]]),
      ex("Remada baixa", "Costas", "POLIA", 90, "", [[TR, 10, 12, 40, 2], [TR, 10, 12, 40, 2], [TR, 10, 12, 40, 2]]),
      ex("Rosca direta com barra", "Bíceps", "BARRA", 60, "", [[TR, 8, 10, 20, 1], [TR, 8, 10, 20, 1]]),
      ex("Rosca martelo", "Bíceps", "HALTERES", 60, "", [[TR, 10, 12, 10, 1], [TR, 10, 12, 10, 1]]),
    ],
  };

  // Sessões antigas: uma do B (pra ter "última vez") e uma do A (o último feito)
  const doneAll = (treino, ajuste = () => null) => treino.exercicios.flatMap((e) =>
    e.series.map((s) => ajuste(e, s) || { seriePrevistaId: s.id, carga: s.carga, reps: s.repsMax, sobra: s.sobraAlvo }));

  const sessoes = [
    {
      id: 501, treinoId: 2, data: daysAgo(7),
      series: doneAll(treinoB, (e, s) => {
        if (e.exercicio.nome === "Crucifixo com halteres") {
          const reps = [12, 11, 10][s.ordem - 1];
          return { seriePrevistaId: s.id, carga: 12, reps, sobra: 1 };
        }
        if (e.exercicio.nome === "Supino reto com barra" && s.tipo === TR) {
          return { seriePrevistaId: s.id, carga: 40, reps: s.ordem === 3 ? 10 : 9, sobra: 1 };
        }
        return null;
      }),
      cardios: [], observacao: "", dor: { nivel: 0, locais: [], outroLocal: "" },
    },
    {
      id: 502, treinoId: 1, data: daysAgo(2),
      series: doneAll(treinoA),
      cardios: [{ tipo: "ESTEIRA", minutos: 15, velocidadeKmh: 6, distanciaKm: null }],
      observacao: "Leg press estava ocupado, fiz por último.",
      dor: { nivel: 0, locais: [], outroLocal: "" },
    },
  ];

  return {
    usuario: { id: 1, nome: "Gabriel", perfis: ["ALUNO"] },
    rotina: {
      id: 10, nome: "Rotina de dezembro", objetivo: "HIPERTROFIA", dificuldade: "INICIANTE",
      tipoDivisao: "SEQUENCIA", treinosPorSemana: 3,
      orientacoes: "Descanse de 60 a 90 segundos entre as séries. Se sentir dor nas articulações, pare o exercício e me avise.",
      treinos: [treinoA, treinoB, treinoC],
    },
    sessoes,
    nextId,
  };
}

// ---------- Persistência no navegador ----------

let db = load();

function load() {
  try {
    if (new URLSearchParams(location.search).get("mock-reset") === "1") localStorage.removeItem(STORAGE_KEY);
    const saved = JSON.parse(localStorage.getItem(STORAGE_KEY));
    if (saved) {
      nextId = saved.nextId;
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

// A professora de exemplo não tem dados no mock: as telas dela ainda são protótipos
const PROFESSORA = { id: 2, nome: "Professora", perfis: ["PROFESSOR"] };

function usuarioLogado() {
  let perfil = null;
  try { perfil = localStorage.getItem(SESSAO_KEY); } catch { /* sem localStorage */ }
  if (perfil === "PROFESSOR") return PROFESSORA;
  if (perfil === "ALUNO") return db.usuario;
  return null;
}

function guardarSessao(perfil) {
  try {
    if (perfil) localStorage.setItem(SESSAO_KEY, perfil);
    else localStorage.removeItem(SESSAO_KEY);
  } catch { /* ignora */ }
}

// ---------- Regras (no backend real isso fica nos services) ----------

function findTreino(treinoId) {
  return db.rotina.treinos.find((t) => t.id === treinoId);
}

function sessoesOrdenadas() {
  return [...db.sessoes].sort((a, b) => (a.data === b.data ? a.id - b.id : a.data < b.data ? -1 : 1));
}

// Em sequência: o próximo é o seguinte ao último treino feito.
function proximoTreino() {
  const { treinos } = db.rotina;
  const ultima = sessoesOrdenadas().at(-1);
  if (!ultima) return { treino: treinos[0], ultima: null };
  const i = treinos.findIndex((t) => t.id === ultima.treinoId);
  return { treino: treinos[(i + 1) % treinos.length], ultima };
}

function semana() {
  const hoje = isoLocal(new Date());
  const inicio = startOfWeek(new Date());
  const datasComTreino = new Set(db.sessoes.map((s) => s.data));
  const dias = [];
  for (let i = 0; i < 7; i++) {
    const d = new Date(inicio);
    d.setDate(d.getDate() + i);
    const data = isoLocal(d);
    let status = "SEM_TREINO";
    if (datasComTreino.has(data)) status = "TREINOU";
    else if (data === hoje) status = "HOJE";
    dias.push({ data, status });
  }
  return {
    meta: db.rotina.treinosPorSemana,
    feitos: dias.filter((d) => d.status === "TREINOU").length,
    dias,
  };
}

function contarSeries(treino) {
  return treino.exercicios.reduce((n, e) => n + e.series.length, 0);
}

function ultimaDataDoTreino(treinoId) {
  return sessoesOrdenadas().filter((s) => s.treinoId === treinoId).at(-1)?.data ?? null;
}

// Última vez que o aluno fez esse exercício do treino: carga e reps das séries de trabalho
function ultimaExecucao(exercicioTreino) {
  const ids = new Set(exercicioTreino.series.filter((s) => s.tipo === TR).map((s) => s.id));
  for (const sessao of sessoesOrdenadas().reverse()) {
    const feitas = sessao.series.filter((s) => ids.has(s.seriePrevistaId));
    if (feitas.length) {
      return {
        data: sessao.data,
        carga: Math.max(...feitas.map((s) => s.carga)),
        reps: feitas.map((s) => s.reps),
      };
    }
  }
  return null;
}

// ---------- Rotas ----------

const routes = [
  // No mock qualquer senha entra. O login "professora" entra como professora;
  // qualquer outro, como o aluno de exemplo.
  ["POST", /^\/login$/, (_m, body) => {
    const professora = String(body?.login ?? "").trim().toLowerCase() === "professora";
    const usuario = professora ? PROFESSORA : db.usuario;
    guardarSessao(usuario.perfis[0]);
    return ok(usuario);
  }],

  ["POST", /^\/logout$/, () => {
    guardarSessao(null);
    return { status: 204, body: null };
  }],

  ["GET", /^\/me$/, () => ok(usuarioLogado())],

  ["GET", /^\/aluno\/inicio$/, () => {
    const { treino, ultima } = proximoTreino();
    const ultimoTreino = ultima ? findTreino(ultima.treinoId) : null;
    return ok({
      proximoTreino: {
        id: treino.id,
        letra: treino.letra,
        nome: treino.nome,
        totalExercicios: treino.exercicios.length,
        totalSeries: contarSeries(treino),
      },
      treinouHoje: ultima?.data === isoLocal(new Date()),
      ultimoFeito: ultima ? { letra: ultimoTreino.letra, nome: ultimoTreino.nome, data: ultima.data } : null,
      semana: semana(),
      rotina: {
        id: db.rotina.id,
        nome: db.rotina.nome,
        objetivo: db.rotina.objetivo,
        tipoDivisao: db.rotina.tipoDivisao,
        orientacoes: db.rotina.orientacoes,
        treinos: db.rotina.treinos.map((t) => ({
          id: t.id,
          letra: t.letra,
          nome: t.nome,
          totalExercicios: t.exercicios.length,
          ultimaData: ultimaDataDoTreino(t.id),
          proximo: t.id === treino.id,
        })),
      },
    });
  }],

  ["GET", /^\/aluno\/treinos\/(\d+)\/execucao$/, (m) => {
    const treino = findTreino(Number(m[1]));
    if (!treino) return notFound("Treino não encontrado");
    return ok({
      id: treino.id,
      letra: treino.letra,
      nome: treino.nome,
      exercicios: treino.exercicios.map((e, i) => ({
        id: e.id,
        ordem: i + 1,
        nome: e.exercicio.nome,
        grupoMuscular: e.exercicio.grupoMuscular,
        cargaPorHalter: e.exercicio.cargaPorHalter,
        descansoSegundos: e.descansoSegundos,
        observacao: e.observacao,
        ultimaExecucao: ultimaExecucao(e),
        series: e.series,
      })),
    });
  }],

  ["POST", /^\/aluno\/sessoes$/, (_m, body) => {
    const treino = findTreino(body?.treinoId);
    if (!treino) return badRequest("Treino inválido");
    if (!body.series?.length && !body.cardios?.length) {
      return badRequest("Registre pelo menos uma série ou um cardio.");
    }
    const sessao = { id: id(), data: isoLocal(new Date()), ...body };
    db.sessoes.push(sessao);
    save();
    return { status: 201, body: { id: sessao.id } };
  }],
];

function ok(body) { return { status: 200, body: structuredClone(body) }; }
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
