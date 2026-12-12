package io.github.gvpoliveira.apptreino.security;

import io.github.gvpoliveira.apptreino.dto.ErroResponse;
import io.github.gvpoliveira.apptreino.dto.MeResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.RequestCacheConfigurer;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.time.Duration;

/**
 * Regras de login e de acesso.
 * <p>
 * Login por formulário com sessão (cookie), como pede o API.md. As páginas HTML
 * são públicas; quem protege os dados é a API: sem sessão, /api/** responde 401,
 * e cada área só abre para o perfil certo.
 */
@Configuration
public class SecurityConfig {

    private final ObjectMapper objectMapper;
    private final LimiteDeTentativas limite;

    public SecurityConfig(ObjectMapper objectMapper, LimiteDeTentativas limite) {
        this.objectMapper = objectMapper;
        this.limite = limite;
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/aluno/**").hasRole("ALUNO")
                        .requestMatchers("/api/professor/**").hasRole("PROFESSOR")
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().permitAll())

                // POST /api/login com os campos "login" e "senha" (formulário).
                // Em vez de redirecionar (padrão do Spring), responde JSON: quem navega é o front.
                .formLogin(form -> form
                        .loginPage("/login.html")
                        .loginProcessingUrl("/api/login")
                        .usernameParameter("login")
                        .passwordParameter("senha")
                        .successHandler((request, response, authentication) -> {
                            limite.registrarSucesso(request.getParameter("login"));
                            responder(response, HttpStatus.OK,
                                    MeResponse.de((UsuarioLogado) authentication.getPrincipal()));
                        })
                        .failureHandler((request, response, exception) -> {
                            limite.registrarFalha(request.getParameter("login"));
                            responder(response, HttpStatus.UNAUTHORIZED, new ErroResponse("Usuário ou senha incorretos."));
                        })
                        .permitAll())
                // Login bloqueado por excesso de senhas erradas: recusa antes de conferir a senha
                .addFilterBefore(new FiltroDeTentativas(), UsernamePasswordAuthenticationFilter.class)

                .logout(logout -> logout
                        .logoutUrl("/api/logout")
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))

                // Proteção contra CSRF: o token vai num cookie (XSRF-TOKEN) e o front devolve
                // ele no cabeçalho X-XSRF-TOKEN em todo POST/PUT/DELETE. Um site malicioso
                // consegue fazer o navegador enviar o cookie de sessão, mas não consegue ler o token.
                .csrf(csrf -> csrf.spa())
                .addFilterAfter(new CsrfCookieFilter(), CsrfFilter.class)

                // Sem login: 401 em JSON (o front manda pra tela de login). Sem permissão: 403.
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, exception) -> responder(response,
                                HttpStatus.UNAUTHORIZED, new ErroResponse("Faça login para continuar.")))
                        .accessDeniedHandler((request, response, exception) -> responder(response,
                                HttpStatus.FORBIDDEN, new ErroResponse(exception instanceof CsrfException
                                        ? "Sua sessão mudou. Recarregue a página e tente de novo."
                                        : "Você não tem acesso a esta área."))))

                // O Spring guardaria a última URL negada pra voltar nela depois do login.
                // Aqui quem decide pra onde ir é o front, então isso só criaria sessões à toa.
                .requestCache(RequestCacheConfigurer::disable);

        return http.build();
    }

    /**
     * Criptografa as senhas com BCrypt. O "delegating" grava o algoritmo junto ({bcrypt}$2a$...),
     * o que permite trocar de algoritmo no futuro sem invalidar as senhas antigas.
     */
    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    /**
     * Responde 429 (Too Many Requests) no POST /api/login enquanto o login estiver bloqueado.
     * Nem confere a senha: assim a senha certa também não passa durante o bloqueio,
     * e quem tenta adivinhar não ganha nenhuma informação nesse tempo.
     */
    private class FiltroDeTentativas extends OncePerRequestFilter {

        @Override
        protected boolean shouldNotFilter(HttpServletRequest request) {
            return !("POST".equals(request.getMethod()) && (request.getContextPath() + "/api/login").equals(request.getRequestURI()));
        }

        @Override
        protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
                throws ServletException, IOException {
            var bloqueio = limite.bloqueioRestante(request.getParameter("login"));
            if (bloqueio.isPresent()) {
                long minutos = Math.max(1, bloqueio.get().plus(Duration.ofSeconds(59)).toMinutes());
                response.setHeader("Retry-After", String.valueOf(bloqueio.get().toSeconds()));
                responder(response, HttpStatus.TOO_MANY_REQUESTS, new ErroResponse(
                        "Muitas senhas erradas. Tente de novo em " + minutos + (minutos == 1 ? " minuto." : " minutos.")));
                return;
            }
            chain.doFilter(request, response);
        }
    }

    private void responder(HttpServletResponse response, HttpStatus status, Object corpo) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        objectMapper.writeValue(response.getWriter(), corpo);
    }
}
