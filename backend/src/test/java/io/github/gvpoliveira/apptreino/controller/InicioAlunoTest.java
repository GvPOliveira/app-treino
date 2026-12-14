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

/** GET /api/aluno/inicio. "Hoje" é quinta, 10/12/2026. */
class InicioAlunoTest extends TesteDeIntegracao {

    private Usuario professora;
    private Usuario aluno;

    @BeforeEach
    void criarUsuarios() {
        professora = cenario.professora();
        aluno = cenario.aluno("Gabriel", "gabriel", professora);
    }

    @Test
    void semRotinaResponde404ComMensagem() throws Exception {
        // Outro aluno tem rotina; este não pode enxergar a dele
        Usuario outroAluno = cenario.aluno("Maria", "maria", professora);
        cenario.rotinaEmSequencia(outroAluno, professora, HOJE);

        mvc.perform(get("/api/aluno/inicio").with(logadoComo(aluno)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mensagem").value("Você ainda não tem uma rotina. Peça pra sua professora montar uma."));
    }

    @Test
    void sequenciaSemNenhumTreinoFeitoComecaPeloA() throws Exception {
        cenario.rotinaEmSequencia(aluno, professora, HOJE);

        mvc.perform(get("/api/aluno/inicio").with(logadoComo(aluno)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.proximoTreino.letra").value("A"))
                .andExpect(jsonPath("$.proximoTreino.totalExercicios").value(1))
                .andExpect(jsonPath("$.proximoTreino.totalSeries").value(3))
                .andExpect(jsonPath("$.treinouHoje").value(false))
                .andExpect(jsonPath("$.ultimoFeito").value(nullValue()))
                .andExpect(jsonPath("$.semana.feitos").value(0));
    }

    @Test
    void sequenciaContinuaDepoisDoUltimoFeito() throws Exception {
        Rotina rotina = cenario.rotinaEmSequencia(aluno, professora, HOJE);
        Treino a = rotina.getTreinos().get(0);
        Treino b = rotina.getTreinos().get(1);
        cenario.treinou(aluno, a, HOJE.minusDays(7)); // quinta passada
        cenario.treinou(aluno, b, HOJE.minusDays(2)); // terça desta semana

        mvc.perform(get("/api/aluno/inicio").with(logadoComo(aluno)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.proximoTreino.letra").value("C"))
                .andExpect(jsonPath("$.proximoTreino.nome").value("Treino C: costas"))
                .andExpect(jsonPath("$.proximoTreino.diaSemana").value(nullValue()))
                .andExpect(jsonPath("$.treinouHoje").value(false))
                .andExpect(jsonPath("$.ultimoFeito.letra").value("B"))
                .andExpect(jsonPath("$.ultimoFeito.data").value("2026-12-08"))
                .andExpect(jsonPath("$.semana.meta").value(3))
                .andExpect(jsonPath("$.semana.feitos").value(1))
                .andExpect(jsonPath("$.semana.dias", hasSize(7)))
                .andExpect(jsonPath("$.semana.dias[*].status").value(contains(
                        "SEM_TREINO", "TREINOU", "SEM_TREINO", "HOJE", "SEM_TREINO", "SEM_TREINO", "SEM_TREINO")))
                .andExpect(jsonPath("$.rotina.nome").value("Rotina de teste"))
                .andExpect(jsonPath("$.rotina.tipoDivisao").value("SEQUENCIA"))
                .andExpect(jsonPath("$.rotina.treinos[*].letra").value(contains("A", "B", "C")))
                .andExpect(jsonPath("$.rotina.treinos[*].proximo").value(contains(false, false, true)))
                .andExpect(jsonPath("$.rotina.treinos[0].ultimaData").value("2026-12-03"))
                .andExpect(jsonPath("$.rotina.treinos[2].ultimaData").value(nullValue()));
    }

    @Test
    void sequenciaVoltaProADepoisDoUltimoTreino() throws Exception {
        Rotina rotina = cenario.rotinaEmSequencia(aluno, professora, HOJE);
        cenario.treinou(aluno, rotina.getTreinos().get(2), HOJE.minusDays(1));

        mvc.perform(get("/api/aluno/inicio").with(logadoComo(aluno)))
                .andExpect(jsonPath("$.proximoTreino.letra").value("A"));
    }

    @Test
    void quemJaTreinouHojeVeOProximoDaSequencia() throws Exception {
        Rotina rotina = cenario.rotinaEmSequencia(aluno, professora, HOJE);
        cenario.treinou(aluno, rotina.getTreinos().get(0), HOJE);

        mvc.perform(get("/api/aluno/inicio").with(logadoComo(aluno)))
                .andExpect(jsonPath("$.treinouHoje").value(true))
                .andExpect(jsonPath("$.proximoTreino.letra").value("B"))
                .andExpect(jsonPath("$.semana.dias[3].status").value("TREINOU"));
    }

    @Test
    void porDiaDaSemanaMarcaFaltaEPrevisto() throws Exception {
        // A na segunda, B na quarta, C na sexta. Treinou só na segunda.
        Rotina rotina = cenario.rotinaPorDiaDaSemana(aluno, professora, HOJE.minusDays(30));
        cenario.treinou(aluno, rotina.getTreinos().get(0), HOJE.minusDays(3));

        mvc.perform(get("/api/aluno/inicio").with(logadoComo(aluno)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.rotina.tipoDivisao").value("DIA_DA_SEMANA"))
                .andExpect(jsonPath("$.semana.dias[*].status").value(contains(
                        "TREINOU", "SEM_TREINO", "FALTOU", "HOJE", "PREVISTO", "SEM_TREINO", "SEM_TREINO")))
                // Quinta não tem treino: o próximo é o de sexta
                .andExpect(jsonPath("$.proximoTreino.letra").value("C"))
                .andExpect(jsonPath("$.proximoTreino.diaSemana").value("FRIDAY"));
    }
}
