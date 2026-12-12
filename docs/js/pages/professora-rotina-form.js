// Página: nova rotina ou editar rotina (professora/rotina-nova.html)
//   ?aluno=ALUNO_ID   cria uma rotina nova pro aluno  ->  POST /professor/alunos/{id}/rotinas
//   ?id=ROTINA_ID     edita a rotina                  ->  PUT  /professor/rotinas/{id}
// Depois de salvar, vai pra tela da rotina, onde a professora monta os treinos.

import { api } from "../api.js";
import { exigirPerfil } from "../sessao.js";
import { $, $$, paramNumero, showError } from "../ui.js";

const alunoId = paramNumero("aluno");
const rotinaId = paramNumero("id");
const form = $("#form-rotina");
const erro = $("#erro");
const botao = $("#salvar");

function marcar(nome, valor) {
  const opcao = form.querySelector(`input[name="${nome}"][value="${valor}"]`);
  if (opcao) opcao.checked = true;
}

function preencher(rotina) {
  form.nome.value = rotina.nome;
  form.objetivo.value = rotina.objetivo;
  marcar("dificuldade", rotina.dificuldade);
  marcar("tipoDivisao", rotina.tipoDivisao);
  form.treinosPorSemana.value = rotina.treinosPorSemana;
  form.orientacoes.value = rotina.orientacoes ?? "";
  // A divisão fica travada na edição: o backend também recusa a troca
  for (const r of $$('input[name="tipoDivisao"]', form)) r.disabled = true;
  $("#aviso-divisao").classList.remove("is-hidden");
}

function dadosDoFormulario() {
  const divisao = form.querySelector('input[name="tipoDivisao"]:checked')?.value ?? null;
  return {
    nome: form.nome.value.trim(),
    objetivo: form.objetivo.value || null,
    dificuldade: form.querySelector('input[name="dificuldade"]:checked')?.value ?? null,
    tipoDivisao: divisao,
    // Por dia da semana o campo fica escondido: a meta vem dos dias que têm treino
    treinosPorSemana: divisao === "SEQUENCIA" ? Number(form.treinosPorSemana.value) || null : null,
    orientacoes: form.orientacoes.value,
  };
}

function mostrarErro(mensagem) {
  erro.textContent = mensagem;
  erro.classList.remove("is-hidden");
}

form.addEventListener("submit", async (ev) => {
  ev.preventDefault();
  erro.classList.add("is-hidden");
  const dados = dadosDoFormulario();
  if (!dados.nome) {
    mostrarErro("Dê um nome pra rotina.");
    form.nome.focus();
    return;
  }
  botao.disabled = true;
  try {
    let id = rotinaId;
    if (rotinaId) await api.put(`/professor/rotinas/${rotinaId}`, dados);
    else id = (await api.post(`/professor/alunos/${alunoId}/rotinas`, dados)).id;
    location.href = `rotina.html?id=${id}`;
  } catch (e) {
    mostrarErro(e.message);
    botao.disabled = false;
  }
});

async function carregar() {
  if (!alunoId && !rotinaId) {
    location.replace("alunos.html");
    return;
  }
  try {
    await exigirPerfil("PROFESSOR");
    if (rotinaId) {
      const rotina = await api.get(`/professor/rotinas/${rotinaId}`);
      preencher(rotina);
      document.title = "Editar rotina";
      $("#titulo").textContent = "Editar rotina";
      $("#contexto").textContent = `Aluno: ${rotina.aluno.nome}`;
      $("#voltar").href = `rotina.html?id=${rotina.id}`;
      $("#voltar-texto").textContent = rotina.nome;
      botao.textContent = "Salvar rotina";
    } else {
      const aluno = await api.get(`/professor/alunos/${alunoId}`);
      $("#contexto").textContent = `Aluno: ${aluno.nome}`;
      $("#voltar").href = `aluno-ficha.html?id=${aluno.id}`;
      $("#voltar-texto").textContent = aluno.nome;
      if (aluno.rotina) {
        const aviso = $("#aviso-substitui");
        aviso.textContent =
          `Esta rotina vai substituir a atual (${aluno.rotina.nome}). O histórico de treinos continua guardado.`;
        aviso.classList.remove("is-hidden");
      }
    }
  } catch (e) {
    showError($("#conteudo"), e.status === 404 ? e.message : "Não foi possível carregar a rotina.", () => location.reload());
    $(".action-bar").classList.add("is-hidden");
  }
}

carregar();
