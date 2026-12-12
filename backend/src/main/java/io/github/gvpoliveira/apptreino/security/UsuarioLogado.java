package io.github.gvpoliveira.apptreino.security;

import io.github.gvpoliveira.apptreino.model.Usuario;
import io.github.gvpoliveira.apptreino.model.enums.Perfil;
import org.springframework.security.core.CredentialsContainer;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.Set;

/**
 * O usuário logado, do jeito que o Spring Security entende (UserDetails).
 * <p>
 * Fica guardado na sessão depois do login. Os controllers recebem ele com
 * {@code @AuthenticationPrincipal} e usam o id daqui, nunca um id vindo da URL.
 * É uma cópia dos dados, não a entidade: entidade JPA não deve ficar presa na sessão HTTP.
 */
public class UsuarioLogado implements UserDetails, CredentialsContainer {

    private final Long id;
    private final String nome;
    private final String login;
    private String senha;
    private final Set<Perfil> perfis;

    public UsuarioLogado(Usuario usuario) {
        this.id = usuario.getId();
        this.nome = usuario.getNome();
        this.login = usuario.getLogin();
        this.senha = usuario.getSenha();
        this.perfis = Set.copyOf(usuario.getPerfis());
    }

    /** Perfil ALUNO vira a autoridade ROLE_ALUNO, que é o que hasRole("ALUNO") confere. */
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return perfis.stream()
                .map(perfil -> new SimpleGrantedAuthority("ROLE_" + perfil.name()))
                .toList();
    }

    @Override
    public String getPassword() {
        return senha;
    }

    @Override
    public String getUsername() {
        return login;
    }

    /** O Spring chama isto depois do login: o hash da senha não precisa ficar guardado na sessão. */
    @Override
    public void eraseCredentials() {
        this.senha = null;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public Set<Perfil> getPerfis() {
        return perfis;
    }
}
