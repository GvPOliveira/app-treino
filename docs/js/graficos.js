// Gráficos simples em SVG, sem biblioteca: linha (um valor ao longo do tempo, ex.: o peso) e
// progressão (carga e repetições de um exercício, treino a treino).
//
// Regras de desenho (iguais em todos):
//  - a marca usa a cor do tema (var(--primary)); textos usam as cores de texto, nunca a da marca;
//  - grade e eixos discretos (1px, cor de linha); linha de referência tracejada, com nome e número;
//  - tocar ou passar o mouse mostra o valor exato numa dica; o desenho em si não põe número em tudo;
//  - nunca dois eixos no mesmo gráfico: medidas de escalas diferentes vão em painéis separados.

const NS = "http://www.w3.org/2000/svg";

function svg(tag, attrs = {}, texto) {
  const el = document.createElementNS(NS, tag);
  for (const [k, v] of Object.entries(attrs)) el.setAttribute(k, v);
  if (texto != null) el.textContent = texto;
  return el;
}

// Valores "redondos" pro eixo: 0, 2, 4, 6...
function passoRedondo(bruto) {
  const base = 10 ** Math.floor(Math.log10(bruto));
  for (const m of [1, 2, 2.5, 5, 10]) if (base * m >= bruto) return base * m;
  return base * 10;
}

const fmt = new Intl.NumberFormat("pt-BR", { maximumFractionDigits: 2 });

// Monta o quadro: <div class="chart"> com o SVG e a dica (tooltip)
function quadro(container, altura, rotulo) {
  const largura = Math.max(260, Math.round(container.clientWidth || 320));
  const raiz = document.createElement("div");
  raiz.className = "chart";
  const desenho = svg("svg", { viewBox: `0 0 ${largura} ${altura}`, width: largura, height: altura, role: "img", "aria-label": rotulo });
  const dica = document.createElement("div");
  dica.className = "chart__tip";
  dica.hidden = true;
  raiz.append(desenho, dica);
  container.replaceChildren(raiz);
  return { raiz, desenho, dica, largura };
}

function mostrarDica(q, x, y, texto) {
  q.dica.textContent = texto;
  q.dica.hidden = false;
  // Mantém a dica dentro do quadro
  const meia = q.dica.offsetWidth / 2;
  const centro = Math.min(Math.max(x, meia), q.largura - meia);
  q.dica.style.left = `${centro}px`;
  q.dica.style.top = `${y}px`;
}

function esconderDica(q) {
  q.dica.hidden = true;
}

/**
 * Linha no tempo: [{ data: Date, valor, dica }], já em ordem.
 * unidade: texto depois do último valor (ex.: "kg").
 */
export function linha(container, pontos, { unidade = "", rotulo = "", formatar = null } = {}) {
  // formatar(valor) troca o número do eixo e do fim da linha (o pace, em segundos, vira "6:10")
  const noEixo = formatar ?? ((v) => fmt.format(v));
  const noFim = formatar ?? ((v) => `${fmt.format(v)} ${unidade}`.trim());
  const altura = 190;
  const q = quadro(container, altura, rotulo);
  const m = { topo: 18, dir: 56, base: 24, esq: 34 };
  const larguraUtil = q.largura - m.esq - m.dir;
  const alturaUtil = altura - m.topo - m.base;

  const valores = pontos.map((p) => p.valor);
  let min = Math.min(...valores);
  let max = Math.max(...valores);
  if (min === max) { min -= 1; max += 1; }
  const passo = passoRedondo((max - min) / 3);
  const yMin = Math.max(0, Math.floor(min / passo) * passo);
  const yMax = Math.ceil(max / passo) * passo;
  const y = (v) => m.topo + alturaUtil - ((v - yMin) / (yMax - yMin)) * alturaUtil;

  const t0 = pontos[0].data.getTime();
  const t1 = pontos.at(-1).data.getTime();
  const x = (d) => (t1 === t0 ? m.esq + larguraUtil / 2 : m.esq + ((d.getTime() - t0) / (t1 - t0)) * larguraUtil);

  for (let v = yMin; v <= yMax + 1e-9; v += passo) {
    q.desenho.append(svg("line", { class: "chart__grid", x1: m.esq, x2: q.largura - m.dir, y1: y(v), y2: y(v) }));
    q.desenho.append(svg("text", { class: "chart__tick", x: m.esq - 6, y: y(v) + 4, "text-anchor": "end" }, noEixo(v)));
  }

  const diaMes = (d) => d.toLocaleDateString("pt-BR", { day: "2-digit", month: "2-digit" });
  q.desenho.append(svg("text", { class: "chart__tick", x: x(pontos[0].data), y: altura - 6, "text-anchor": pontos.length > 1 ? "start" : "middle" }, diaMes(pontos[0].data)));
  if (pontos.length > 1) {
    q.desenho.append(svg("text", { class: "chart__tick", x: x(pontos.at(-1).data), y: altura - 6, "text-anchor": "end" }, diaMes(pontos.at(-1).data)));
  }

  if (pontos.length > 1) {
    const d = pontos.map((p, i) => `${i ? "L" : "M"}${x(p.data)},${y(p.valor)}`).join(" ");
    q.desenho.append(svg("path", { class: "chart__line", d }));
  }
  const cruz = svg("line", { class: "chart__cross", y1: m.topo, y2: m.topo + alturaUtil, visibility: "hidden" });
  q.desenho.append(cruz);
  for (const p of pontos) {
    q.desenho.append(svg("circle", { class: "chart__dot", cx: x(p.data), cy: y(p.valor), r: 4 }));
  }
  // Valor do último treino, no fim da linha
  const ultimo = pontos.at(-1);
  q.desenho.append(svg("text", { class: "chart__end", x: x(ultimo.data) + 9, y: y(ultimo.valor) + 4 }, noFim(ultimo.valor)));

  // Toque/mouse em qualquer ponto do gráfico: mostra o treino mais perto
  const alvo = svg("rect", { class: "chart__hit", x: 0, y: 0, width: q.largura, height: altura, tabindex: 0, "aria-label": rotulo });
  const perto = (evento) => {
    const caixa = q.desenho.getBoundingClientRect();
    const px = ((evento.clientX - caixa.left) / caixa.width) * q.largura;
    return pontos.reduce((melhor, p) => (Math.abs(x(p.data) - px) < Math.abs(x(melhor.data) - px) ? p : melhor));
  };
  const mostrar = (p) => {
    cruz.setAttribute("x1", x(p.data));
    cruz.setAttribute("x2", x(p.data));
    cruz.setAttribute("visibility", "visible");
    mostrarDica(q, x(p.data), y(p.valor) - 10, p.dica);
  };
  alvo.addEventListener("pointermove", (e) => mostrar(perto(e)));
  alvo.addEventListener("pointerdown", (e) => mostrar(perto(e)));
  alvo.addEventListener("focus", () => mostrar(ultimo));
  const sair = () => { cruz.setAttribute("visibility", "hidden"); esconderDica(q); };
  alvo.addEventListener("pointerleave", sair);
  alvo.addEventListener("blur", sair);
  q.desenho.append(alvo);
}

/**
 * Progressão de um exercício, um treino por posição (do mais antigo pro mais novo):
 *  - em cima, a carga da melhor série (linha com pontos), com o recorde num anel;
 *  - embaixo, as repetições dessa série (colunas), com a faixa prevista tracejada.
 * Carga e repetições têm escalas diferentes: cada uma tem o seu painel e o seu eixo, alinhados
 * pelo treino. Assim dá pra ver a dupla progressão: as repetições sobem com a carga parada,
 * até a carga subir e as repetições voltarem pro começo da faixa.
 *
 * pontos: [{ data: Date, carga, reps, dica, recorde }]
 * semCarga: só o painel das repetições. alturaCarga e alturaReps: a altura de cada painel, em px.
 * porTempo: exercício medido em tempo (prancha): o painel de baixo é o tempo, em segundos (o nome do
 *   painel diz a unidade; o número na coluna fica sem ela, pra caber).
 */
export function progressao(container, pontos, {
  semCarga = false, porTempo = false, repsMin, repsMax, unidade = "kg", rotulo = "", alturaCarga: carga = 110, alturaReps: reps = 72,
} = {}) {
  const m = { esq: 34, dir: 52, base: 22 };
  const alturaCarga = semCarga ? 0 : carga;
  const alturaReps = semCarga ? Math.max(reps, 110) : reps;
  // Cada painel tem o nome em cima (16px) e um respiro antes dos dados
  const topoCarga = 22;
  const topoReps = semCarga ? 22 : topoCarga + alturaCarga + 40;
  const altura = topoReps + alturaReps + m.base;
  const q = quadro(container, altura, rotulo);
  const larguraUtil = q.largura - m.esq - m.dir;

  const faixa = larguraUtil / pontos.length;
  const x = (i) => m.esq + faixa * i + faixa / 2;

  // --- Carga ---
  let yCarga = null;
  if (!semCarga) {
    q.desenho.append(svg("text", { class: "chart__panel", x: 0, y: topoCarga - 10 }, `Carga (${unidade})`));
    let min = Math.min(...pontos.map((p) => p.carga));
    let max = Math.max(...pontos.map((p) => p.carga));
    if (min === max) { min -= 1; max += 1; }
    const passo = passoRedondo((max - min) / 3);
    const yMin = Math.max(0, Math.floor(min / passo) * passo);
    const yMax = Math.ceil(max / passo) * passo;
    yCarga = (v) => topoCarga + alturaCarga - ((v - yMin) / (yMax - yMin)) * alturaCarga;
    for (let v = yMin; v <= yMax + 1e-9; v += passo) {
      q.desenho.append(svg("line", { class: "chart__grid", x1: m.esq, x2: q.largura - m.dir, y1: yCarga(v), y2: yCarga(v) }));
      q.desenho.append(svg("text", { class: "chart__tick", x: m.esq - 6, y: yCarga(v) + 4, "text-anchor": "end" }, fmt.format(v)));
    }
    if (pontos.length > 1) {
      const d = pontos.map((p, i) => `${i ? "L" : "M"}${x(i)},${yCarga(p.carga)}`).join(" ");
      q.desenho.append(svg("path", { class: "chart__line", d }));
    }
    pontos.forEach((p, i) => {
      if (p.recorde) q.desenho.append(svg("circle", { class: "chart__recorde", cx: x(i), cy: yCarga(p.carga), r: 8 }));
      q.desenho.append(svg("circle", { class: "chart__dot", cx: x(i), cy: yCarga(p.carga), r: 4 }));
    });
    const ultimo = pontos.at(-1);
    q.desenho.append(svg("text", { class: "chart__end", x: x(pontos.length - 1) + 12, y: yCarga(ultimo.carga) + 4 },
      `${fmt.format(ultimo.carga)} ${unidade}`));
  }

  // --- Repetições ---
  q.desenho.append(svg("text", { class: "chart__panel", x: 0, y: topoReps - 10 }, porTempo ? "Tempo (s)" : "Repetições"));
  const maxReps = Math.max(1, ...pontos.map((p) => p.reps), repsMax ?? 0);
  const passoReps = passoRedondo(maxReps / 2);
  const topo = Math.ceil(maxReps / passoReps) * passoReps;
  const yReps = (v) => topoReps + alturaReps - (v / topo) * alturaReps;
  for (let v = 0; v <= topo; v += passoReps) {
    q.desenho.append(svg("line", { class: "chart__grid", x1: m.esq, x2: q.largura - m.dir, y1: yReps(v), y2: yReps(v) }));
    q.desenho.append(svg("text", { class: "chart__tick", x: m.esq - 6, y: yReps(v) + 4, "text-anchor": "end" }, v));
  }
  // Faixa prevista: mínimo e máximo tracejados, com o nome na direita. Fica atrás das colunas:
  // aparece entre elas, e a coluna mostra onde chegou sem a linha riscar o número
  if (repsMin && repsMax) {
    const linhas = repsMin === repsMax ? [[repsMax, `meta ${repsMax}`, 0]] : [[repsMax, `máx ${repsMax}`, -1], [repsMin, `mín ${repsMin}`, 1]];
    // Muito perto uma da outra: afasta os nomes pra não encavalar
    const afastar = repsMin !== repsMax && yReps(repsMin) - yReps(repsMax) < 12 ? 4 : 0;
    for (const [v, nome, lado] of linhas) {
      q.desenho.append(svg("line", { class: "chart__ref", x1: m.esq, x2: q.largura - m.dir, y1: yReps(v), y2: yReps(v) }));
      q.desenho.append(svg("text", { class: "chart__ref-label", x: q.largura - m.dir + 6, y: yReps(v) + 4 + lado * afastar }, nome));
    }
  }

  const larguraBarra = Math.max(3, Math.min(18, faixa * 0.6));
  pontos.forEach((p, i) => {
    if (p.reps <= 0) return;
    const xb = x(i) - larguraBarra / 2;
    const yTopo = yReps(p.reps);
    const base = yReps(0);
    const r = Math.min(4, larguraBarra / 2, (base - yTopo) / 2);
    // Topo arredondado, base reta no eixo
    q.desenho.append(svg("path", {
      class: "chart__bar",
      d: `M${xb},${base} V${yTopo + r} Q${xb},${yTopo} ${xb + r},${yTopo} H${xb + larguraBarra - r} Q${xb + larguraBarra},${yTopo} ${xb + larguraBarra},${yTopo + r} V${base} Z`,
    }));
  });
  // Só o último treino ganha o número escrito; os outros, na dica. Dentro da coluna, se ela tem altura,
  // pra não encavalar com a faixa tracejada, que costuma passar logo acima.
  const ultimo = pontos.at(-1);
  const dentro = yReps(0) - yReps(ultimo.reps) >= 22 && larguraBarra >= 14;
  q.desenho.append(svg("text", {
    class: dentro ? "chart__end chart__end--dentro" : "chart__end",
    x: x(pontos.length - 1),
    y: dentro ? yReps(ultimo.reps) + 15 : yReps(ultimo.reps) - 6,
    "text-anchor": "middle",
  }, ultimo.reps));

  // Datas: a do primeiro e a do último treino
  const diaMes = (d) => d.toLocaleDateString("pt-BR", { day: "2-digit", month: "2-digit" });
  q.desenho.append(svg("text", { class: "chart__tick", x: x(0), y: altura - 6, "text-anchor": pontos.length > 1 ? "start" : "middle" }, diaMes(pontos[0].data)));
  if (pontos.length > 1) {
    q.desenho.append(svg("text", { class: "chart__tick", x: x(pontos.length - 1), y: altura - 6, "text-anchor": "end" }, diaMes(ultimo.data)));
  }

  // Uma régua só, atravessando os dois painéis: o mesmo treino em cima e embaixo
  const cruz = svg("line", { class: "chart__cross", y1: semCarga ? topoReps : topoCarga, y2: topoReps + alturaReps, visibility: "hidden" });
  q.desenho.insertBefore(cruz, q.desenho.firstChild);
  let atual = pontos.length - 1;
  const mostrar = (i) => {
    atual = i;
    cruz.setAttribute("x1", x(i));
    cruz.setAttribute("x2", x(i));
    cruz.setAttribute("visibility", "visible");
    const yDica = semCarga ? yReps(pontos[i].reps) - 10 : yCarga(pontos[i].carga) - 12;
    mostrarDica(q, x(i), yDica, pontos[i].dica);
  };
  const alvo = svg("rect", { class: "chart__hit", x: 0, y: 0, width: q.largura, height: altura, tabindex: 0, "aria-label": rotulo });
  const perto = (evento) => {
    const caixa = q.desenho.getBoundingClientRect();
    const px = ((evento.clientX - caixa.left) / caixa.width) * q.largura;
    return Math.min(pontos.length - 1, Math.max(0, Math.floor((px - m.esq) / faixa)));
  };
  alvo.addEventListener("pointermove", (e) => mostrar(perto(e)));
  alvo.addEventListener("pointerdown", (e) => mostrar(perto(e)));
  alvo.addEventListener("focus", () => mostrar(atual));
  // Pelo teclado: setas andam de treino em treino
  alvo.addEventListener("keydown", (e) => {
    if (e.key === "ArrowLeft" && atual > 0) mostrar(atual - 1);
    else if (e.key === "ArrowRight" && atual < pontos.length - 1) mostrar(atual + 1);
    else return;
    e.preventDefault();
  });
  const sair = () => { cruz.setAttribute("visibility", "hidden"); esconderDica(q); };
  alvo.addEventListener("pointerleave", sair);
  alvo.addEventListener("blur", sair);
  q.desenho.append(alvo);
}
