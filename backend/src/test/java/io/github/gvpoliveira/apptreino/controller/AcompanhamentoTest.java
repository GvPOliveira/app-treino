package io.github.gvpoliveira.apptreino.controller;

import io.github.gvpoliveira.apptreino.TesteDeIntegracao;
import io.github.gvpoliveira.apptreino.model.Rotina;
import io.github.gvpoliveira.apptreino.model.Treino;
import io.github.gvpoliveira.apptreino.model.Usuario;
import io.github.gvpoliveira.apptreino.model.enums.LocalDor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Início, lista de alunos, ficha e anotações da professora. */
class AcompanhamentoTest extends TesteDeIntegracao {

    private Usuario professora;
    private Usuario aluno;
    private Usuario alunoDeOutra;
    private Rotina rotina;

    @BeforeEach
    void montarCenario() {
        professora = cenario.professora();
        aluno = cenario.aluno("Gabriel", "gabriel", professora);
        rotina = cenario.rotinaEmSequencia(aluno, professora, HOJE);

        Usuario outraProfessora = cenario.professora("Bia", "bia");
        alunoDeOutra = cenario.aluno("Carlos", "carlos", outraProfessora);
        Rotina rotinaDoCarlos = cenario.rotinaEmSequencia(alunoDeOutra, outraProfessora, HOJE);
        cenario.treinou(alunoDeOutra, rotinaDoCarlos.getTreinos().getFirst(), HOJE);
    }

    @Test
    void inicioMostraOsUltimosTreinosDosAlunosDela() throws Exception {
        Treino a = rotina.getTreinos().get(0);
        Treino b = rotina.getTreinos().get(1);
        cenario.treinou(aluno, a, HOJE.minusDays(3));
        // Crucifixo com 12 (o máximo da faixa): o aviso de subir a carga é só do aluno
        cenario.treinou(aluno, b, HOJE.minusDays(1), 40, 10, 9, 12);

        mvc.perform(get("/api/professor/inicio").with(logadoComo(professora)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalAlunos").value(1))
                .andExpect(jsonPath("$.ultimosTreinos", hasSize(2))) // o treino do aluno da outra não aparece
                .andExpect(jsonPath("$.ultimosTreinos[0].aluno.nome").value("Gabriel"))
                .andExpect(jsonPath("$.ultimosTreinos[0].letra").value("B"))
                .andExpect(jsonPath("$.ultimosTreinos[0].data").value("2026-12-09"))
                .andExpect(jsonPath("$.ultimosTreinos[0].registradaEm").value("2026-12-09T21:00:00Z"))
                .andExpect(jsonPath("$.ultimosTreinos[0].dor").value(nullValue()))
                .andExpect(jsonPath("$.ultimosTreinos[0].subirCarga").doesNotExist())
                // Supino com os 40 previstos (não mudou); crucifixo com 40 e 12 previstos (subiu)
                .andExpect(jsonPath("$.ultimosTreinos[0].mudancasDeCarga", hasSize(1)))
                .andExpect(jsonPath("$.ultimosTreinos[0].mudancasDeCarga[0].exercicio").value("Crucifixo"))
                .andExpect(jsonPath("$.ultimosTreinos[0].mudancasDeCarga[0].cargaPorHalter").value(true))
                .andExpect(jsonPath("$.ultimosTreinos[0].mudancasDeCarga[0].de").value(12.0))
                .andExpect(jsonPath("$.ultimosTreinos[0].mudancasDeCarga[0].para").value(40.0))
                .andExpect(jsonPath("$.ultimosTreinos[1].letra").value("A"));
    }

    @Test
    void dorComLocaisApareceNoInicioENaFicha() throws Exception {
        // Os locais ficam numa tabela à parte, que o Hibernate só carrega quando alguém lê.
        // O JSON é escrito depois que a transação fechou, então o resumo precisa levar uma cópia.
        cenario.treinouComDor(aluno, rotina.getTreinos().getFirst(), HOJE, 3, LocalDor.JOELHO, LocalDor.TORNOZELO);

        mvc.perform(get("/api/professor/inicio").with(logadoComo(professora)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ultimosTreinos[0].dor.nivel").value(3))
                .andExpect(jsonPath("$.ultimosTreinos[0].dor.locais", contains("TORNOZELO", "JOELHO")));
        mvc.perform(get("/api/professor/alunos/{id}", aluno.getId()).with(logadoComo(professora)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ultimoTreino.dor.locais", contains("TORNOZELO", "JOELHO")));
    }

    @Test
    void listaSoOsAlunosDelaComRotinaEUltimoTreino() throws Exception {
        cenario.aluno("Ana Júlia", "anaju", professora); // sem rotina e sem treino
        cenario.treinou(aluno, rotina.getTreinos().getFirst(), HOJE.minusDays(2));

        mvc.perform(get("/api/professor/alunos").with(logadoComo(professora)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].nome").value("Ana Júlia"))
                .andExpect(jsonPath("$[0].rotina").value(nullValue()))
                .andExpect(jsonPath("$[0].ultimoTreino").value(nullValue()))
                .andExpect(jsonPath("$[1].nome").value("Gabriel"))
                .andExpect(jsonPath("$[1].rotina").value("Rotina de teste"))
                .andExpect(jsonPath("$[1].ultimoTreino").value("2026-12-08"));
    }

    @Test
    void fichaMostraRotinaSemanaEUltimoTreino() throws Exception {
        cenario.treinou(aluno, rotina.getTreinos().get(0), HOJE.minusDays(2));

        mvc.perform(get("/api/professor/alunos/{id}", aluno.getId()).with(logadoComo(professora)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Gabriel"))
                .andExpect(jsonPath("$.anotacoes").value(nullValue()))
                .andExpect(jsonPath("$.rotina.nome").value("Rotina de teste"))
                .andExpect(jsonPath("$.rotina.letras", hasSize(3)))
                .andExpect(jsonPath("$.rotina.metaSemanal").value(3))
                .andExpect(jsonPath("$.rotina.proximoTreino.letra").value("B"))
                .andExpect(jsonPath("$.semana.feitos").value(1))
                .andExpect(jsonPath("$.semana.dias", hasSize(7)))
                .andExpect(jsonPath("$.ultimoTreino.letra").value("A"));
    }

    @Test
    void fichaDeAlunoSemRotinaVemSemRotinaESemSemana() throws Exception {
        Usuario novo = cenario.aluno("Novo", "novo", professora);

        mvc.perform(get("/api/professor/alunos/{id}", novo.getId()).with(logadoComo(professora)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rotina").value(nullValue()))
                .andExpect(jsonPath("$.semana").value(nullValue()))
                .andExpect(jsonPath("$.ultimoTreino").value(nullValue()));
    }

    @Test
    void alunoDeOutraProfessoraResponde404() throws Exception {
        mvc.perform(get("/api/professor/alunos/{id}", alunoDeOutra.getId()).with(logadoComo(professora)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensagem").value("Aluno não encontrado."));
        mvc.perform(put("/api/professor/alunos/{id}/anotacoes", alunoDeOutra.getId())
                        .with(logadoComo(professora)).with(comTokenCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"anotacoes\": \"x\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void anotacoesSaoGravadasEEmBrancoViramNulo() throws Exception {
        mvc.perform(put("/api/professor/alunos/{id}/anotacoes", aluno.getId())
                        .with(logadoComo(professora)).with(comTokenCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"anotacoes\": \"  Quer ganhar força.  \"}"))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/professor/alunos/{id}", aluno.getId()).with(logadoComo(professora)))
                .andExpect(jsonPath("$.anotacoes").value("Quer ganhar força."));

        mvc.perform(put("/api/professor/alunos/{id}/anotacoes", aluno.getId())
                        .with(logadoComo(professora)).with(comTokenCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"anotacoes\": \"   \"}"))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/professor/alunos/{id}", aluno.getId()).with(logadoComo(professora)))
                .andExpect(jsonPath("$.anotacoes").value(nullValue()));
    }

    @Test
    void alunoNaoEntraNasRotasDaProfessora() throws Exception {
        mvc.perform(get("/api/professor/inicio").with(logadoComo(aluno)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/professor/alunos/{id}", aluno.getId()).with(logadoComo(aluno)))
                .andExpect(status().isForbidden());
    }
}
