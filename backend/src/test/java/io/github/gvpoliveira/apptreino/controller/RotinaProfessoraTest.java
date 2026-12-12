package io.github.gvpoliveira.apptreino.controller;

import io.github.gvpoliveira.apptreino.TesteDeIntegracao;
import io.github.gvpoliveira.apptreino.model.Rotina;
import io.github.gvpoliveira.apptreino.model.Usuario;
import io.github.gvpoliveira.apptreino.repository.RotinaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** A professora cria, vê e edita rotinas. */
class RotinaProfessoraTest extends TesteDeIntegracao {

    private static final String ROTINA_NOVA = """
            {"nome": "Rotina de janeiro", "objetivo": "FORCA", "dificuldade": "INTERMEDIARIO",
             "tipoDivisao": "SEQUENCIA", "treinosPorSemana": 4, "orientacoes": "  Aqueça bem.  "}
            """;

    @Autowired
    private RotinaRepository rotinaRepository;

    private Usuario professora;
    private Usuario aluno;
    private Rotina rotinaAtual;

    @BeforeEach
    void montarCenario() {
        professora = cenario.professora();
        aluno = cenario.aluno("Gabriel", "gabriel", professora);
        rotinaAtual = cenario.rotinaEmSequencia(aluno, professora, HOJE.minusDays(30));
    }

    @Test
    void rotinaNovaEntraNoLugarDaAtualSemApagarAAntiga() throws Exception {
        cenario.treinou(aluno, rotinaAtual.getTreinos().getFirst(), HOJE.minusDays(1));

        criarRotina(aluno.getId(), ROTINA_NOVA)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber());

        Rotina nova = rotinaRepository.findByAlunoIdAndAtivaTrue(aluno.getId()).orElseThrow();
        assertThat(nova.getNome()).isEqualTo("Rotina de janeiro");
        assertThat(nova.getOrientacoes()).isEqualTo("Aqueça bem.");
        assertThat(nova.getDataInicio()).isEqualTo(HOJE);
        assertThat(rotinaRepository.findById(rotinaAtual.getId()).orElseThrow().isAtiva()).isFalse();

        // Sem treinos ainda: o aluno recebe o aviso
        mvc.perform(get("/api/aluno/inicio").with(logadoComo(aluno)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensagem").value("Sua rotina ainda não tem treinos. Assim que a professora montar, eles aparecem aqui."));
    }

    @Test
    void emSequenciaOsTreinosPorSemanaSaoObrigatorios() throws Exception {
        criarRotina(aluno.getId(), """
                {"nome": "R", "objetivo": "FORCA", "dificuldade": "INICIANTE", "tipoDivisao": "SEQUENCIA"}
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Informe quantos treinos por semana."));
    }

    @Test
    void porDiaDaSemanaNaoPrecisaDosTreinosPorSemana() throws Exception {
        criarRotina(aluno.getId(), """
                {"nome": "R", "objetivo": "FORCA", "dificuldade": "INICIANTE", "tipoDivisao": "DIA_DA_SEMANA"}
                """)
                .andExpect(status().isCreated());
    }

    @Test
    void mostraARotinaComOsTreinosEOProximo() throws Exception {
        cenario.treinou(aluno, rotinaAtual.getTreinos().getFirst(), HOJE.minusDays(2));

        mvc.perform(get("/api/professor/rotinas/{id}", rotinaAtual.getId()).with(logadoComo(professora)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Rotina de teste"))
                .andExpect(jsonPath("$.ativa").value(true))
                .andExpect(jsonPath("$.aluno.nome").value("Gabriel"))
                .andExpect(jsonPath("$.treinos", hasSize(3)))
                .andExpect(jsonPath("$.treinos[0].ultimaData").value("2026-12-08"))
                .andExpect(jsonPath("$.treinos[0].totalSeries").value(3))
                .andExpect(jsonPath("$.treinos[1].proximo").value(true));
    }

    @Test
    void editaOsDadosMasNaoADivisao() throws Exception {
        mvc.perform(put("/api/professor/rotinas/{id}", rotinaAtual.getId())
                        .with(logadoComo(professora)).with(comTokenCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(ROTINA_NOVA))
                .andExpect(status().isNoContent());
        assertThat(rotinaRepository.findById(rotinaAtual.getId()).orElseThrow().getTreinosPorSemana()).isEqualTo(4);

        mvc.perform(put("/api/professor/rotinas/{id}", rotinaAtual.getId())
                        .with(logadoComo(professora)).with(comTokenCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(ROTINA_NOVA.replace("SEQUENCIA", "DIA_DA_SEMANA")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value(
                        "A divisão de uma rotina não muda depois de criada. Pra trocar, crie uma rotina nova."));
    }

    @Test
    void rotinaDeAlunoDeOutraProfessoraResponde404() throws Exception {
        Usuario outra = cenario.professora("Bia", "bia");

        mvc.perform(get("/api/professor/rotinas/{id}", rotinaAtual.getId()).with(logadoComo(outra)))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/professor/rotinas/{id}", rotinaAtual.getId())
                        .with(logadoComo(outra)).with(comTokenCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(ROTINA_NOVA))
                .andExpect(status().isNotFound());
        criarRotinaComo(outra, aluno.getId(), ROTINA_NOVA)
                .andExpect(status().isNotFound());
        assertThat(rotinaRepository.findByAlunoIdAndAtivaTrue(aluno.getId()).orElseThrow().getId())
                .isEqualTo(rotinaAtual.getId());
    }

    private ResultActions criarRotina(Long alunoId, String corpo) throws Exception {
        return criarRotinaComo(professora, alunoId, corpo);
    }

    private ResultActions criarRotinaComo(Usuario quem, Long alunoId, String corpo) throws Exception {
        return mvc.perform(post("/api/professor/alunos/{id}/rotinas", alunoId)
                .with(logadoComo(quem)).with(comTokenCsrf())
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }
}
