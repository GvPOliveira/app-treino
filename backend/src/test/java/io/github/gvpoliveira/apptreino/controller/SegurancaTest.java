package io.github.gvpoliveira.apptreino.controller;

import io.github.gvpoliveira.apptreino.Cenario;
import io.github.gvpoliveira.apptreino.TesteDeIntegracao;
import io.github.gvpoliveira.apptreino.model.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Login, CSRF e quem pode acessar o quê. */
class SegurancaTest extends TesteDeIntegracao {

    private Usuario professora;
    private Usuario aluno;

    @BeforeEach
    void criarUsuarios() {
        professora = cenario.professora();
        aluno = cenario.aluno("Gabriel", "gabriel", professora);
    }

    @Test
    void semLoginAApiResponde401EmJson() throws Exception {
        mvc.perform(get("/api/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensagem").value("Faça login para continuar."));
    }

    @Test
    void paginasSaoPublicasEJaEntregamOCookieDoCsrf() throws Exception {
        // O Spring Security escreve o cookie direto no cabeçalho Set-Cookie,
        // por isso a conferência é no cabeçalho, e não com cookie().exists(...)
        mvc.perform(get("/login.html"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.SET_COOKIE, startsWith("XSRF-TOKEN=")));
    }

    @Test
    void loginCertoDevolveOUsuario() throws Exception {
        mvc.perform(post("/api/login").param("login", "gabriel").param("senha", Cenario.SENHA).with(comTokenCsrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Gabriel"))
                .andExpect(jsonPath("$.perfis[0]").value("ALUNO"));
    }

    @Test
    void loginIgnoraMaiusculasEEspacos() throws Exception {
        mvc.perform(post("/api/login").param("login", " Gabriel ").param("senha", Cenario.SENHA).with(comTokenCsrf()))
                .andExpect(status().isOk());
    }

    @Test
    void senhaErradaResponde401() throws Exception {
        mvc.perform(post("/api/login").param("login", "gabriel").param("senha", "errada").with(comTokenCsrf()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensagem").value("Usuário ou senha incorretos."));
    }

    @Test
    void loginSemTokenCsrfEhRecusado() throws Exception {
        mvc.perform(post("/api/login").param("login", "gabriel").param("senha", Cenario.SENHA))
                .andExpect(status().isForbidden());
    }

    @Test
    void postSemTokenCsrfEhRecusadoMesmoLogado() throws Exception {
        mvc.perform(post("/api/aluno/sessoes").with(logadoComo(aluno))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void meDevolveQuemEstaLogado() throws Exception {
        mvc.perform(get("/api/me").with(logadoComo(professora)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(professora.getId()))
                .andExpect(jsonPath("$.nome").value("Ana"))
                .andExpect(jsonPath("$.perfis[0]").value("PROFESSOR"));
    }

    @Test
    void professoraNaoAcessaAsRotasDoAluno() throws Exception {
        mvc.perform(get("/api/aluno/inicio").with(logadoComo(professora)))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.mensagem").value("Você não tem acesso a esta área."));
    }

    @Test
    void logoutEncerraASessao() throws Exception {
        mvc.perform(post("/api/logout").with(logadoComo(aluno)).with(comTokenCsrf()))
                .andExpect(status().isNoContent());
    }

    @Test
    void cincoSenhasErradasBloqueiamOLoginMesmoComASenhaCerta() throws Exception {
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/login").param("login", "gabriel").param("senha", "errada").with(comTokenCsrf()))
                    .andExpect(status().isUnauthorized());
        }
        mvc.perform(post("/api/login").param("login", " Gabriel ").param("senha", Cenario.SENHA).with(comTokenCsrf()))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.mensagem").value("Muitas senhas erradas. Tente de novo em 15 minutos."));
    }

    @Test
    void loginCertoZeraAsFalhas() throws Exception {
        for (int i = 0; i < 4; i++) {
            mvc.perform(post("/api/login").param("login", "gabriel").param("senha", "errada").with(comTokenCsrf()));
        }
        mvc.perform(post("/api/login").param("login", "gabriel").param("senha", Cenario.SENHA).with(comTokenCsrf()))
                .andExpect(status().isOk());
        for (int i = 0; i < 4; i++) {
            mvc.perform(post("/api/login").param("login", "gabriel").param("senha", "errada").with(comTokenCsrf()));
        }
        mvc.perform(post("/api/login").param("login", "gabriel").param("senha", Cenario.SENHA).with(comTokenCsrf()))
                .andExpect(status().isOk());
    }
}
