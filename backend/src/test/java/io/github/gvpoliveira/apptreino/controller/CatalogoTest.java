package io.github.gvpoliveira.apptreino.controller;

import io.github.gvpoliveira.apptreino.TesteDeIntegracao;
import io.github.gvpoliveira.apptreino.model.Exercicio;
import io.github.gvpoliveira.apptreino.model.Usuario;
import io.github.gvpoliveira.apptreino.repository.ExercicioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Catálogo de exercícios. */
class CatalogoTest extends TesteDeIntegracao {

    @Autowired
    private ExercicioRepository exercicioRepository;

    private Usuario professora;

    @BeforeEach
    void montarCenario() {
        professora = cenario.professora();
        exercicioRepository.save(new Exercicio("Supino reto", "Peito", false));
        exercicioRepository.save(new Exercicio("Rosca martelo", "Bíceps", true));
        exercicioRepository.save(new Exercicio("Crucifixo", "Peito", true));
    }

    @Test
    void listaPorGrupoMuscularEDepoisPorNome() throws Exception {
        mvc.perform(get("/api/professor/exercicios").with(logadoComo(professora)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].nome").value("Rosca martelo"))
                .andExpect(jsonPath("$[0].cargaPorHalter").value(true))
                .andExpect(jsonPath("$[1].nome").value("Crucifixo"))
                .andExpect(jsonPath("$[2].nome").value("Supino reto"));
    }

    @Test
    void criaExercicioNovo() throws Exception {
        mvc.perform(post("/api/professor/exercicios").with(logadoComo(professora)).with(comTokenCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\": \" Hack squat \", \"grupoMuscular\": \"Pernas\", \"cargaPorHalter\": false}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.nome").value("Hack squat"));
    }

    @Test
    void nomeRepetidoMesmoComOutrasMaiusculasEhRecusado() throws Exception {
        mvc.perform(post("/api/professor/exercicios").with(logadoComo(professora)).with(comTokenCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\": \"SUPINO RETO\", \"grupoMuscular\": \"Peito\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Já existe um exercício com esse nome no catálogo."));
    }

    @Test
    void criaExercicioPorTempo() throws Exception {
        mvc.perform(post("/api/professor/exercicios").with(logadoComo(professora)).with(comTokenCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\": \"Prancha lateral\", \"grupoMuscular\": \"Abdômen\", \"porTempo\": true}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.porTempo").value(true))
                .andExpect(jsonPath("$.cargaPorHalter").value(false));
    }

    @Test
    void editaOExercicioDoCatalogo() throws Exception {
        Long id = exercicioRepository.findByNome("Rosca martelo").orElseThrow().getId();

        // Trocar só as maiúsculas do próprio nome não conta como repetido
        mvc.perform(put("/api/professor/exercicios/{id}", id).with(logadoComo(professora)).with(comTokenCsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\": \" Rosca Martelo \", \"grupoMuscular\": \"Bíceps\", \"cargaPorHalter\": false, \"porTempo\": true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Rosca Martelo"))
                .andExpect(jsonPath("$.cargaPorHalter").value(false))
                .andExpect(jsonPath("$.porTempo").value(true));

        mvc.perform(get("/api/professor/exercicios").with(logadoComo(professora)))
                .andExpect(jsonPath("$[0].nome").value("Rosca Martelo"))
                .andExpect(jsonPath("$[0].porTempo").value(true));
    }

    @Test
    void editarComONomeDeOutroOuSemSerProfessoraEhRecusado() throws Exception {
        Long id = exercicioRepository.findByNome("Crucifixo").orElseThrow().getId();
        String corpo = "{\"nome\": \"supino reto\", \"grupoMuscular\": \"Peito\"}";

        mvc.perform(put("/api/professor/exercicios/{id}", id).with(logadoComo(professora)).with(comTokenCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content(corpo))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Já existe um exercício com esse nome no catálogo."));
        mvc.perform(put("/api/professor/exercicios/{id}", 99999999).with(logadoComo(professora)).with(comTokenCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nome\": \"X\", \"grupoMuscular\": \"Peito\"}"))
                .andExpect(status().isNotFound());
        mvc.perform(put("/api/professor/exercicios/{id}", id)
                        .with(logadoComo(cenario.aluno("Gabriel", "gabriel", professora))).with(comTokenCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nome\": \"X\", \"grupoMuscular\": \"Peito\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void exercicioSemGrupoEhRecusado() throws Exception {
        mvc.perform(post("/api/professor/exercicios").with(logadoComo(professora)).with(comTokenCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nome\": \"Novo\", \"grupoMuscular\": \"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Informe o grupo muscular."));
    }
}
