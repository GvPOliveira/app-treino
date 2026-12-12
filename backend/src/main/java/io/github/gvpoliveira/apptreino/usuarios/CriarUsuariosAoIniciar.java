package io.github.gvpoliveira.apptreino.usuarios;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Cria ou atualiza as contas configuradas logo depois que o app sobe.
 * <p>
 * Order(1): roda antes dos dados de exemplo do perfil dev, que precisam das contas.
 * Fora do perfil test: os testes criam os próprios usuários e chamam o
 * {@link CadastroDeUsuarios} direto quando precisam.
 */
@Component
@Profile("!test")
@Order(1)
public class CriarUsuariosAoIniciar implements ApplicationRunner {

    private final CadastroDeUsuarios cadastro;
    private final UsuariosConfigurados usuarios;

    public CriarUsuariosAoIniciar(CadastroDeUsuarios cadastro, UsuariosConfigurados usuarios) {
        this.cadastro = cadastro;
        this.usuarios = usuarios;
    }

    @Override
    public void run(ApplicationArguments args) {
        cadastro.sincronizar(usuarios);
    }
}
