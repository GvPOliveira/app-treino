package io.github.gvpoliveira.apptreino.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Garante que o cookie XSRF-TOKEN chegue ao navegador já na primeira página.
 * <p>
 * O Spring Security só gera o token quando alguém pede por ele. Como as páginas
 * são HTML estático, ninguém pediria, e o primeiro POST (o login) falharia por
 * falta do token. Este filtro pede o token em toda requisição.
 */
class CsrfCookieFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        CsrfToken csrfToken = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        if (csrfToken != null) {
            csrfToken.getToken();
        }
        filterChain.doFilter(request, response);
    }
}
