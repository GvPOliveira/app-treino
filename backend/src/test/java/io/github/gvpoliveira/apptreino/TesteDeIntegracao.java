package io.github.gvpoliveira.apptreino;

import io.github.gvpoliveira.apptreino.model.Usuario;
import io.github.gvpoliveira.apptreino.security.UsuarioLogado;
import jakarta.servlet.http.Cookie;
import io.github.gvpoliveira.apptreino.security.LimiteDeTentativas;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

/**
 * Base dos testes de integração: sobe o app inteiro (Spring + PostgreSQL de teste)
 * e chama a API pelo MockMvc, do mesmo jeito que o front chamaria.
 * <p>
 * Precisa do banco app_treino_test rodando (ver README do backend).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({TesteDeIntegracao.RelogioParado.class, Cenario.class})
public abstract class TesteDeIntegracao {

    /** "Hoje" em todos os testes: quinta, 10/12/2026. A semana vai de 07/12 (segunda) a 13/12 (domingo). */
    protected static final LocalDate HOJE = LocalDate.of(2026, 12, 10);

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected Cenario cenario;

    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    private LimiteDeTentativas limiteDeTentativas;

    /** Cada teste começa com o banco vazio, sem depender da ordem em que os testes rodam. */
    @BeforeEach
    void limparBanco() {
        jdbc.execute("""
                truncate table usuario, usuario_perfil, exercicio, rotina, treino, exercicio_treino,
                               serie_prevista, sessao, sessao_dor_local, sessao_cardio, serie_feita, treino_cardio, inscricao_push,
                               medida_corporal, plano_corrida, corrida_prevista, corrida, corrida_dor_local,
                               spring_session, spring_session_attributes
                restart identity cascade
                """);
        // O contexto do Spring é reaproveitado entre os testes: sem isso, senhas erradas de um teste
        // contariam no limite de outro
        limiteDeTentativas.limpar();
    }

    /** Faz a requisição como se esse usuário estivesse logado. */
    protected static RequestPostProcessor logadoComo(Usuario usuario) {
        return user(new UsuarioLogado(usuario));
    }

    /**
     * Faz o que o navegador faz: manda o cookie XSRF-TOKEN e repete o valor no
     * cabeçalho X-XSRF-TOKEN. O backend confere se os dois batem.
     * <p>
     * Não usamos o csrf() do spring-security-test porque ele troca, de vez, o
     * repositório de tokens do app por um de sessão, e aí os outros testes
     * deixam de ver o cookie.
     */
    protected static RequestPostProcessor comTokenCsrf() {
        return request -> {
            String token = UUID.randomUUID().toString();
            request.setCookies(new Cookie("XSRF-TOKEN", token));
            request.addHeader("X-XSRF-TOKEN", token);
            return request;
        };
    }

    /** Troca o relógio do app por um parado em HOJE, às 10h de São Paulo. */
    @TestConfiguration
    static class RelogioParado {

        @Bean
        @Primary
        Clock relogioDeTeste() {
            ZoneId saoPaulo = ZoneId.of("America/Sao_Paulo");
            return Clock.fixed(HOJE.atTime(10, 0).atZone(saoPaulo).toInstant(), saoPaulo);
        }
    }
}
