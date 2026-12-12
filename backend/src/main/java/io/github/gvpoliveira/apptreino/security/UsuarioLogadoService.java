package io.github.gvpoliveira.apptreino.security;

import io.github.gvpoliveira.apptreino.repository.UsuarioRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/** Diz ao Spring Security como achar um usuário pelo login. A conferência da senha é com ele. */
@Service
public class UsuarioLogadoService implements UserDetailsService {

    private final UsuarioRepository usuarioRepository;

    public UsuarioLogadoService(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String login) {
        // O teclado do celular costuma pôr a primeira letra maiúscula: "Gabriel" e "gabriel" entram igual
        String loginNormalizado = login == null ? "" : login.trim().toLowerCase(Locale.ROOT);
        return usuarioRepository.findByLogin(loginNormalizado)
                .map(UsuarioLogado::new)
                .orElseThrow(() -> new UsernameNotFoundException("Usuário não encontrado"));
    }
}
