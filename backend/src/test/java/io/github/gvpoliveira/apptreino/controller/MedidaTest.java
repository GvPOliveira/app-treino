package io.github.gvpoliveira.apptreino.controller;

import io.github.gvpoliveira.apptreino.TesteDeIntegracao;
import io.github.gvpoliveira.apptreino.model.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Peso e medidas: GET, PUT e DELETE de /api/aluno/medidas. */
class MedidaTest extends TesteDeIntegracao {

    private Usuario professora;
    private Usuario aluno;

    @BeforeEach
    void criarUsuarios() {
        professora = cenario.professora();
        aluno = cenario.aluno("Gabriel", "gabriel", professora);
    }

    private ResultActions registrar(Usuario quem, LocalDate data, String corpo) throws Exception {
        return mvc.perform(put("/api/aluno/medidas/{data}", data).with(logadoComo(quem)).with(comTokenCsrf())
                .contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    @Test
    void registraSoOQueMediuEListaDaMaisNovaPraMaisAntiga() throws Exception {
        registrar(aluno, HOJE.minusDays(7), """
                { "pesoKg": 80.2 }
                """)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data").value(HOJE.minusDays(7).toString()))
                .andExpect(jsonPath("$.pesoKg").value(80.2))
                .andExpect(jsonPath("$.cinturaCm").isEmpty());
        registrar(aluno, HOJE, """
                { "pesoKg": 79.4, "gorduraPercentual": 18.5, "cinturaCm": 84, "bracoCm": 36.5 }
                """)
                .andExpect(status().isCreated());

        mvc.perform(get("/api/aluno/medidas").with(logadoComo(aluno)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].data").value(HOJE.toString()))
                .andExpect(jsonPath("$[0].pesoKg").value(79.4))
                .andExpect(jsonPath("$[0].gorduraPercentual").value(18.5))
                .andExpect(jsonPath("$[0].bracoCm").value(36.5))
                .andExpect(jsonPath("$[0].coxaCm").isEmpty())
                .andExpect(jsonPath("$[1].pesoKg").value(80.2));
    }

    @Test
    void registrarDeNovoNoMesmoDiaSubstituiInteiro() throws Exception {
        registrar(aluno, HOJE, """
                { "pesoKg": 790, "cinturaCm": 84 }
                """).andExpect(status().isBadRequest());
        registrar(aluno, HOJE, """
                { "pesoKg": 97, "cinturaCm": 84 }
                """).andExpect(status().isCreated());

        // Corrigiu o peso e não mandou a cintura: a cintura sai (vale o que veio, inteiro)
        registrar(aluno, HOJE, """
                { "pesoKg": 79 }
                """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pesoKg").value(79.0))
                .andExpect(jsonPath("$.cinturaCm").isEmpty());

        assertThat(jdbc.queryForObject("select count(*) from medida_corporal", Integer.class)).isEqualTo(1);
    }

    @Test
    void recusaMedidaVaziaForaDaFaixaOuNoFuturo() throws Exception {
        registrar(aluno, HOJE, "{}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("Preencha pelo menos uma medida."));
        registrar(aluno, HOJE, """
                { "pesoKg": 780 }
                """)
                .andExpect(jsonPath("$.mensagem").value("O peso vai de 20 a 400 kg."));
        registrar(aluno, HOJE, """
                { "gorduraPercentual": 0 }
                """)
                .andExpect(jsonPath("$.mensagem").value("A gordura vai de 1% a 75%."));
        registrar(aluno, HOJE, """
                { "cinturaCm": 840 }
                """)
                .andExpect(jsonPath("$.mensagem").value("As medidas vão de 10 a 250 cm."));
        registrar(aluno, HOJE.plusDays(1), """
                { "pesoKg": 79 }
                """)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.mensagem").value("A data da medida não pode ser no futuro."));
        mvc.perform(put("/api/aluno/medidas/15-12-2026").with(logadoComo(aluno)).with(comTokenCsrf())
                        .contentType(MediaType.APPLICATION_JSON).content("{ \"pesoKg\": 79 }"))
                .andExpect(status().isBadRequest());

        assertThat(jdbc.queryForObject("select count(*) from medida_corporal", Integer.class)).isZero();
    }

    @Test
    void excluiAMedidaDoDia() throws Exception {
        registrar(aluno, HOJE, """
                { "pesoKg": 79 }
                """).andExpect(status().isCreated());

        mvc.perform(delete("/api/aluno/medidas/{data}", HOJE).with(logadoComo(aluno)).with(comTokenCsrf()))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/aluno/medidas/{data}", HOJE).with(logadoComo(aluno)).with(comTokenCsrf()))
                .andExpect(status().isNotFound());
        mvc.perform(get("/api/aluno/medidas").with(logadoComo(aluno)))
                .andExpect(jsonPath("$", hasSize(0)));
    }

    @Test
    void cadaAlunoSoVeEMexeNasProprias() throws Exception {
        Usuario outra = cenario.aluno("Maria", "maria", professora);
        registrar(aluno, HOJE, """
                { "pesoKg": 79 }
                """).andExpect(status().isCreated());
        // O mesmo dia pra outra aluna é outra medição (o "único" é por aluno e dia)
        registrar(outra, HOJE, """
                { "pesoKg": 60 }
                """).andExpect(status().isCreated());

        mvc.perform(get("/api/aluno/medidas").with(logadoComo(outra)))
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].pesoKg").value(60.0));
        mvc.perform(delete("/api/aluno/medidas/{data}", HOJE).with(logadoComo(outra)).with(comTokenCsrf()))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/aluno/medidas").with(logadoComo(aluno)))
                .andExpect(jsonPath("$[0].pesoKg").value(79.0));

        // A professora não usa essas rotas (são do perfil ALUNO)
        mvc.perform(get("/api/aluno/medidas").with(logadoComo(professora)))
                .andExpect(status().isForbidden());
    }
}
