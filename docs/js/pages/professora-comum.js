// Pedaços de tela usados em mais de uma página da professora.

import { num, LOCAIS_DOR, CARDIOS } from "../ui.js";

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

// "20 min de esteira a 6,5 km/h"
export function textoDoCardio(c) {
  let texto = `${c.minutos} min de ${CARDIOS[c.tipo] ?? "cardio"}`;
  if (c.velocidadeKmh != null) texto += ` a ${num(c.velocidadeKmh)} km/h`;
  else if (c.distanciaKm != null) texto += `, ${num(c.distanciaKm)} km`;
  return texto;
}

// Selos de um treino registrado: dor (amarelo) e progressão de carga (verde).
// O aviso de "pode subir a carga" é só do aluno; aqui aparece quando ele de fato subiu.
export function tagsDoTreino(treino) {
  const tags = [];
  const dor = textoDaDor(treino.dor);
  if (dor) tags.push(badge(dor, "warn"));
  for (const p of treino.progressoes ?? []) tags.push(badge(`Subiu a carga: ${p.exercicio}`, "ok"));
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
export function textoDaProgressao(p) {
  return `${p.exercicio}: de ${num(p.de)} para ${num(p.para)} kg${p.cargaPorHalter ? " por halter" : ""}.`;
}
