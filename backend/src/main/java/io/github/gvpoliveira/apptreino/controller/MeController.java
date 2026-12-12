package io.github.gvpoliveira.apptreino.controller;

import io.github.gvpoliveira.apptreino.dto.MeResponse;
import io.github.gvpoliveira.apptreino.security.UsuarioLogado;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/me")
public class MeController {

    /** Quem está logado. O Spring entrega o usuário da sessão em @AuthenticationPrincipal. */
    @GetMapping
    public MeResponse me(@AuthenticationPrincipal UsuarioLogado usuario) {
        return MeResponse.de(usuario);
    }
}
