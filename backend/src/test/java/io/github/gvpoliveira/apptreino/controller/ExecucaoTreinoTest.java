package io.github.gvpoliveira.apptreino.controller;

import io.github.gvpoliveira.apptreino.TesteDeIntegracao;
import io.github.gvpoliveira.apptreino.model.Rotina;
import io.github.gvpoliveira.apptreino.model.Treino;
import io.github.gvpoliveira.apptreino.model.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** GET /api/aluno/treinos/{id}/execucao */
class ExecucaoTreinoTest extends TesteDeIntegracao {

    private Usuario professora;
    private Usuario aluno;
    private Rotina rotina;

    @BeforeEach
    void criarRotina() {
        professora = cenario.professora();
        aluno = cenario.aluno("Gabriel", "gabriel", professora);
        rotina = cenario.rotinaEmSequencia(aluno, professora, HOJE);
    }

    @Test
    void devolveOTreinoComExerciciosESeriesEmOrdem() throws Exception {
        Treino b = rotina.getTreinos().get(1);

        mvc.perform(get("/api/aluno/treinos/{id}/execucao", b.getId()).with(logadoComo(aluno)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(b.getId()))
                .andExpect(jsonPath("$.letra").value("B"))
                .andExpect(jsonPath("$.exercicios", hasSize(2)))
                .andExpect(jsonPath("$.exercicios[0].id").value(b.getExercicios().get(0).getId()))
                .andExpect(jsonPath("$.exercicios[0].ordem").value(1))
                .andExpect(jsonPath("$.exercicios[0].nome").value("Supino"))
                .andExpect(jsonPath("$.exercicios[0].descansoSegundos").value(90))
                .andExpect(jsonPath("$.exercicios[0].observacao").value("Sobe 2 kg se bater 10"))
                .andExpect(jsonPath("$.exercicios[0].cargaPorHalter").value(false))
                .andExpect(jsonPath("$.exercicios[0].ultimaExecucao").value(nullValue()))
                .andExpect(jsonPath("$.exercicios[0].series", hasSize(2)))
                .andExpect(jsonPath("$.exercicios[0].series[0].ordem").value(1))
                .andExpect(jsonPath("$.exercicios[0].series[0].tipo").value("TRABALHO"))
                .andExpect(jsonPath("$.exercicios[0].series[0].repsMin").value(8))
                .andExpect(jsonPath("$.exercicios[0].series[0].repsMax").value(10))
                .andExpect(jsonPath("$.exercicios[0].series[0].carga").value(40.0))
                .andExpect(jsonPath("$.exercicios[0].series[0].sobraAlvo").value(2))
                .andExpect(jsonPath("$.exercicios[1].cargaPorHalter").value(true))
                .andExpect(jsonPath("$.exercicios[1].series[0].sobraAlvo").value(nullValue()));
    }

    @Test
    void ultimaExecucaoEhASessaoMaisRecenteSoComSeriesDeTrabalho() throws Exception {
        Treino a = rotina.getTreinos().get(0); // 1 aquecimento (20 kg) + 2 de trabalho
        cenario.treinou(aluno, a, HOJE.minusDays(9), 45, 10, 10);
        cenario.treinou(aluno, a, HOJE.minusDays(2), 50, 10, 9);

        mvc.perform(get("/api/aluno/treinos/{id}/execucao", a.getId()).with(logadoComo(aluno)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exercicios[0].ultimaExecucao.data").value("2026-12-08"))
                .andExpect(jsonPath("$.exercicios[0].ultimaExecucao.carga").value(50.0))
                .andExpect(jsonPath("$.exercicios[0].ultimaExecucao.reps").value(contains(10, 9)))
                // da última vez não fez 10 nas duas séries de trabalho (faixa de 8 a 10)
                .andExpect(jsonPath("$.exercicios[0].ultimaExecucao.podeSubirCarga").value(false));
    }

    @Test
    void ultimaExecucaoAvisaQuandoOAlunoJaPodeSubirACarga() throws Exception {
        Treino a = rotina.getTreinos().get(0);
        cenario.treinou(aluno, a, HOJE.minusDays(2), 50, 10, 10); // máximo da faixa com a carga prevista

        mvc.perform(get("/api/aluno/treinos/{id}/execucao", a.getId()).with(logadoComo(aluno)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exercicios[0].ultimaExecucao.podeSubirCarga").value(true));
    }

    @Test
    void ultimaExecucaoNaoMisturaOutroAluno() throws Exception {
        Usuario outroAluno = cenario.aluno("Maria", "maria", professora);
        Rotina rotinaDaMaria = cenario.rotinaEmSequencia(outroAluno, professora, HOJE);
        cenario.treinou(outroAluno, rotinaDaMaria.getTreinos().get(0), HOJE.minusDays(1), 80, 10, 10);
        Treino a = rotina.getTreinos().get(0);

        mvc.perform(get("/api/aluno/treinos/{id}/execucao", a.getId()).with(logadoComo(aluno)))
                .andExpect(jsonPath("$.exercicios[0].ultimaExecucao").value(nullValue()));
    }

    @Test
    void treinoDeOutroAlunoResponde404() throws Exception {
        Usuario outroAluno = cenario.aluno("Maria", "maria", professora);
        Treino treinoDaMaria = cenario.rotinaEmSequencia(outroAluno, professora, HOJE).getTreinos().get(0);

        mvc.perform(get("/api/aluno/treinos/{id}/execucao", treinoDaMaria.getId()).with(logadoComo(aluno)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensagem").value("Treino não encontrado."));
    }

    @Test
    void idQueNaoEhNumeroResponde400() throws Exception {
        mvc.perform(get("/api/aluno/treinos/abc/execucao").with(logadoComo(aluno)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").exists());
    }
}
