package io.github.gvpoliveira.apptreino.dto;

import io.github.gvpoliveira.apptreino.model.enums.Perfil;
import io.github.gvpoliveira.apptreino.security.UsuarioLogado;

import java.util.List;

/** Resposta de GET /api/me e do login. */
public record MeResponse(Long id, String nome, List<Perfil> perfis) {

    public static MeResponse de(UsuarioLogado usuario) {
        // Ordenado pra resposta sair sempre igual (Set não tem ordem)
        List<Perfil> perfis = usuario.getPerfis().stream().sorted().toList();
        return new MeResponse(usuario.getId(), usuario.getNome(), perfis);
    }
}
