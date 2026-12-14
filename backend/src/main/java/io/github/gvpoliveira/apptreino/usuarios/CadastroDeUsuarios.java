package io.github.gvpoliveira.apptreino.usuarios;

import io.github.gvpoliveira.apptreino.model.Usuario;
import io.github.gvpoliveira.apptreino.model.enums.Perfil;
import io.github.gvpoliveira.apptreino.repository.UsuarioRepository;
import io.github.gvpoliveira.apptreino.usuarios.UsuariosConfigurados.Conta;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Deixa o banco igual à configuração: cria as contas que faltam e atualiza o nome
 * e a senha das que mudaram. Roda toda vez que o app sobe (ver {@link CriarUsuariosAoIniciar}).
 */
@Service
public class CadastroDeUsuarios {

    private static final Logger log = LoggerFactory.getLogger(CadastroDeUsuarios.class);

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;

    public CadastroDeUsuarios(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public void sincronizar(UsuariosConfigurados config) {
        Conta contaProfessora = config.professora();
        // Chave da configuração de cada aluno -> conta; só entram as preenchidas
        Map<String, Conta> alunos = new LinkedHashMap<>();
        alunos.put("aluno", config.aluno());
        alunos.put("aluno2", config.aluno2());
        alunos.values().removeIf(conta -> conta == null || !conta.configurada());
        boolean temProfessora = contaProfessora != null && contaProfessora.configurada();

        if (!temProfessora && alunos.isEmpty()) {
            log.warn("Nenhum usuário configurado: ninguém consegue entrar no app. "
                    + "Preencha o segredos.properties (veja o segredos.exemplo.properties) "
                    + "ou as variáveis de ambiente APP_USUARIOS_*.");
            return;
        }
        recusarLoginRepetido(temProfessora ? contaProfessora : null, alunos.values());

        Optional<Usuario> professora = temProfessora
                ? Optional.of(criarOuAtualizar(contaProfessora, Perfil.PROFESSOR, "professora"))
                : Optional.empty();
        alunos.forEach((chave, conta) -> {
            Usuario aluno = criarOuAtualizar(conta, Perfil.ALUNO, chave);
            professora.ifPresent(p -> vincular(aluno, p));
        });
    }

    /** Duas contas com o mesmo login brigariam pelo mesmo usuário no banco. */
    private static void recusarLoginRepetido(Conta professora, Collection<Conta> alunos) {
        List<Conta> contas = new ArrayList<>(alunos);
        if (professora != null) {
            contas.add(professora);
        }
        Set<String> vistos = new HashSet<>();
        for (Conta conta : contas) {
            if (!vistos.add(Usuario.normalizarLogin(conta.login()))) {
                throw new IllegalStateException("Duas contas estão com o mesmo login ("
                        + Usuario.normalizarLogin(conta.login()) + "). Use logins diferentes.");
            }
        }
    }

    private Usuario criarOuAtualizar(Conta conta, Perfil perfil, String chave) {
        if (conta.senha() == null || conta.senha().isBlank()) {
            // Falhar ao subir é melhor que criar uma conta sem senha ou subir sem ninguém perceber
            throw new IllegalStateException("Falta a senha em app.usuarios." + chave + ".senha.");
        }
        String login = Usuario.normalizarLogin(conta.login());
        String nome = nomeOuPadrao(conta.nome(), login);

        Optional<Usuario> existente = usuarioRepository.findByLogin(login);
        if (existente.isEmpty()) {
            Usuario novo = new Usuario(nome, login, passwordEncoder.encode(conta.senha()), Set.of(perfil));
            log.info("Usuário {} criado ({}).", login, chave);
            return usuarioRepository.save(novo);
        }

        Usuario usuario = existente.get();
        if (!usuario.getPerfis().equals(Set.of(perfil))) {
            throw new IllegalStateException("O usuário " + login + " já existe com outro perfil ("
                    + usuario.getPerfis() + "). Troque o login em app.usuarios." + chave + ".login.");
        }
        if (!usuario.getNome().equals(nome)) {
            usuario.alterarNome(nome);
            log.info("Nome do usuário {} atualizado.", login);
        }
        // O banco só tem o hash: a única forma de saber se a senha mudou é conferir com o matches
        if (!passwordEncoder.matches(conta.senha(), usuario.getSenha())) {
            usuario.alterarSenha(passwordEncoder.encode(conta.senha()));
            log.info("Senha do usuário {} atualizada.", login);
        }
        return usuario; // dentro da transação, o Hibernate grava as alterações sozinho no fim do método
    }

    private static void vincular(Usuario aluno, Usuario professora) {
        Usuario atual = aluno.getProfessor();
        if (atual == null || !atual.getId().equals(professora.getId())) {
            aluno.vincularProfessor(professora);
        }
    }

    /** Sem nome configurado, usa o login com a primeira letra maiúscula: "beto" vira "Beto". */
    private static String nomeOuPadrao(String nome, String login) {
        if (nome != null && !nome.isBlank()) {
            return nome.strip();
        }
        return login.substring(0, 1).toUpperCase(Locale.ROOT) + login.substring(1);
    }
}
