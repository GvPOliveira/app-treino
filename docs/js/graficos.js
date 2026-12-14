// Gráficos simples em SVG, sem biblioteca: colunas (treinos por semana) e linha (carga ao longo do tempo).
//
// Regras de desenho (iguais nos dois):
//  - a marca usa a cor do tema (var(--primary)); textos usam as cores de texto, nunca a da marca;
//  - grade e eixos discretos (1px, cor de linha); linha de referência tracejada, com nome e número;
//  - tocar ou passar o mouse mostra o valor exato numa dica; o desenho em si não põe número em tudo.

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

const fmt = new Intl.NumberFormat("pt-BR", { maximumFractionDigits: 1 });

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
 * Colunas, uma por item: [{ rotulo, valor, dica }].
 * referencia (opcional): { valor, nome } -> linha tracejada, ex.: a meta de treinos por semana.
 */
export function colunas(container, itens, { referencia, rotulo = "" } = {}) {
  const altura = 170;
  const q = quadro(container, altura, rotulo);
  const m = { topo: 16, dir: 44, base: 24, esq: 26 };
  const larguraUtil = q.largura - m.esq - m.dir;
  const alturaUtil = altura - m.topo - m.base;

  const maximo = Math.max(1, ...itens.map((i) => i.valor), referencia?.valor ?? 0);
  const passo = Math.max(1, Math.ceil(maximo / 4));
  const topo = passo * Math.ceil(maximo / passo);
  const y = (v) => m.topo + alturaUtil - (v / topo) * alturaUtil;

  // Grade e números do eixo
  for (let v = 0; v <= topo; v += passo) {
    q.desenho.append(svg("line", { class: "chart__grid", x1: m.esq, x2: q.largura - m.dir, y1: y(v), y2: y(v) }));
    q.desenho.append(svg("text", { class: "chart__tick", x: m.esq - 6, y: y(v) + 4, "text-anchor": "end" }, v));
  }

  const faixa = larguraUtil / itens.length;
  const larguraBarra = Math.min(24, faixa * 0.6);
  // Rótulos de baixo: só alguns, pra não encavalar
  const cada = Math.ceil(itens.length / Math.max(1, Math.floor(larguraUtil / 44)));

  itens.forEach((item, i) => {
    const centro = m.esq + faixa * i + faixa / 2;
    if (item.valor > 0) {
      const x = centro - larguraBarra / 2;
      const yTopo = y(item.valor);
      const base = y(0);
      const r = Math.min(4, (base - yTopo) / 2);
      // Topo arredondado (4px), base reta no eixo
      q.desenho.append(svg("path", {
        class: "chart__bar",
        d: `M${x},${base} V${yTopo + r} Q${x},${yTopo} ${x + r},${yTopo} H${x + larguraBarra - r} Q${x + larguraBarra},${yTopo} ${x + larguraBarra},${yTopo + r} V${base} Z`,
      }));
    }
    if ((itens.length - 1 - i) % cada === 0) {
      q.desenho.append(svg("text", { class: "chart__tick", x: centro, y: altura - 6, "text-anchor": "middle" }, item.rotulo));
    }
    // Área de toque: a faixa inteira, maior que a coluna
    const alvo = svg("rect", { class: "chart__hit", x: m.esq + faixa * i, y: m.topo, width: faixa, height: alturaUtil, tabindex: 0, "aria-label": item.dica });
    const mostrar = () => mostrarDica(q, centro, y(item.valor) - 8, item.dica);
    alvo.addEventListener("pointerenter", mostrar);
    alvo.addEventListener("pointerdown", mostrar);
    alvo.addEventListener("focus", mostrar);
    alvo.addEventListener("blur", () => esconderDica(q));
    q.desenho.append(alvo);
  });

  if (referencia) {
    const yr = y(referencia.valor);
    q.desenho.append(svg("line", { class: "chart__ref", x1: m.esq, x2: q.largura - m.dir, y1: yr, y2: yr }));
    q.desenho.append(svg("text", { class: "chart__ref-label", x: q.largura - m.dir + 4, y: yr + 4 }, `${referencia.nome} ${referencia.valor}`));
  }
  q.raiz.addEventListener("pointerleave", () => esconderDica(q));
}

/**
 * Linha no tempo: [{ data: Date, valor, dica }], já em ordem.
 * unidade: texto depois do último valor (ex.: "kg").
 */
export function linha(container, pontos, { unidade = "", rotulo = "" } = {}) {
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
    q.desenho.append(svg("text", { class: "chart__tick", x: m.esq - 6, y: y(v) + 4, "text-anchor": "end" }, fmt.format(v)));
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
  q.desenho.append(svg("text", { class: "chart__end", x: x(ultimo.data) + 9, y: y(ultimo.valor) + 4 }, `${fmt.format(ultimo.valor)} ${unidade}`.trim()));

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
