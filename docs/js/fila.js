// Treinos finalizados sem internet: ficam guardados no celular (localStorage)
// e são enviados quando a conexão voltar.
//
// Cada treino leva um idCliente (UUID) gerado no celular. Se o envio chegar ao
// servidor mas a resposta se perder no caminho, o app tenta de novo com o mesmo
// idCliente e o servidor devolve o treino já gravado, sem criar uma cópia.
// Isso se chama idempotência: repetir a mesma operação dá o mesmo resultado.

import { api, ApiError } from "./api.js";

const CHAVE = "app-treino:fila-treinos";

function ler() {
  try {
    const fila = JSON.parse(localStorage.getItem(CHAVE));
    return Array.isArray(fila) ? fila : [];
  } catch {
    return [];
  }
}

function gravar(fila) {
  try {
    if (fila.length) localStorage.setItem(CHAVE, JSON.stringify(fila));
    else localStorage.removeItem(CHAVE);
  } catch { /* sem espaço: o treino fica só na memória desta página */ }
}

// Separado por conta: um treino da conta A nunca é enviado com o login da conta B
export const pendentes = (usuarioId) => ler().filter((item) => item.usuarioId === usuarioId);

export function guardar(usuarioId, corpo) {
  const fila = ler().filter((item) => item.corpo.idCliente !== corpo.idCliente);
  fila.push({ usuarioId, corpo, guardadoEm: new Date().toISOString(), erro: null });
  gravar(fila);
}

export function descartar(idCliente) {
  gravar(ler().filter((item) => item.corpo.idCliente !== idCliente));
}

// Erro de rede (sem internet) ou do servidor (5xx): vale tentar de novo depois.
// Erro 4xx: o servidor recusou o treino; tentar de novo daria o mesmo erro.
export const valeTentarDeNovo = (err) => !(err instanceof ApiError) || err.status >= 500;

let enviando = null;

// Envia os treinos guardados desta conta, na ordem. Para no primeiro erro de rede.
// Devolve quantos foram enviados agora.
export function enviarPendentes(usuarioId) {
  enviando ??= (async () => {
    let enviados = 0;
    try {
      for (const item of pendentes(usuarioId)) {
        if (item.erro) continue;
        try {
          await api.post("/aluno/sessoes", item.corpo);
          descartar(item.corpo.idCliente);
          enviados++;
        } catch (err) {
          if (valeTentarDeNovo(err)) break;
          gravar(ler().map((i) => (i.corpo.idCliente === item.corpo.idCliente ? { ...i, erro: err.message } : i)));
        }
      }
    } finally {
      enviando = null;
    }
    return enviados;
  })();
  return enviando;
}
