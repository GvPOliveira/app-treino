// Pedaços de tela usados em mais de uma página da professora.

import { num, LOCAIS_DOR, textoDoCardio } from "../ui.js";

function badge(texto, tipo) {
  const span = document.createElement("span");
  span.className = `badge badge--${tipo}`;
  span.textContent = texto;
  return span;
}

// "Dor 3/10, tornozelo e joelho"; null se não teve dor
export function textoDaDor(dor) {
  if (!dor || dor.nivel === 0) return null;
  const locais = dor.locais.map((l) => (l === "OUTRO" && dor.outroLocal) || LOCAIS_DOR[l] || l);
  return `Dor ${dor.nivel}/10${locais.length ? ", " + locais.join(" e ") : ""}`;
}

// O texto do cardio é o mesmo nas telas do aluno e da professora: fica no ui.js
export { textoDoCardio };

// Selos de um treino registrado: dor (amarelo) e mudança de carga (verde quando subiu, cinza quando baixou).
// O aviso de "pode subir a carga" é só do aluno; aqui aparece o que ele de fato fez.
export const subiu = (m) => m.para > m.de;

export function tagsDoTreino(treino) {
  const tags = [];
  const dor = textoDaDor(treino.dor);
  if (dor) tags.push(badge(dor, "warn"));
  for (const m of treino.mudancasDeCarga ?? []) {
    tags.push(subiu(m) ? badge(`Subiu a carga: ${m.exercicio}`, "ok") : badge(`Baixou a carga: ${m.exercicio}`, "neutral"));
  }
  return tags;
}

// Letra que o próximo treino da rotina vai receber: a seguinte à maior que já existe.
// Mesma regra do backend (Rotina.proximaLetra); null quando já chegou no Z.
export function proximaLetra(letras) {
  if (!letras.length) return "A";
  const maior = letras.reduce((a, b) => (a > b ? a : b));
  return maior === "Z" ? null : String.fromCharCode(maior.charCodeAt(0) + 1);
}

// "Em sequência, 3 por semana" ou "Por dia da semana"
export function textoDaDivisao(tipoDivisao, metaSemanal) {
  return tipoDivisao === "SEQUENCIA"
    ? `Em sequência, ${metaSemanal} por semana`
    : "Por dia da semana";
}

// "Supino: de 40 para 42,5 kg" (com "por halter" quando é o caso)
export function textoDaMudancaDeCarga(m) {
  return `${m.exercicio}: de ${num(m.de)} para ${num(m.para)} kg${m.cargaPorHalter ? " por halter" : ""}.`;
}
