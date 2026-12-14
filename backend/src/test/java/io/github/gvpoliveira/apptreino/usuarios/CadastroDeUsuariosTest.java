package io.github.gvpoliveira.apptreino.usuarios;

import io.github.gvpoliveira.apptreino.TesteDeIntegracao;
import io.github.gvpoliveira.apptreino.model.Usuario;
import io.github.gvpoliveira.apptreino.model.enums.Perfil;
import io.github.gvpoliveira.apptreino.repository.UsuarioRepository;
import io.github.gvpoliveira.apptreino.usuarios.UsuariosConfigurados.Conta;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Criação das contas a partir da configuração (app.usuarios). */
class CadastroDeUsuariosTest extends TesteDeIntegracao {

    private static final Conta PROFESSORA = new Conta("Ana", "ana", "senha-da-ana");
    private static final Conta ALUNO = new Conta("", " Beto ", "senha-do-beto");

    @Autowired
    private CadastroDeUsuarios cadastro;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void criaAsDuasContasComPerfilSenhaCriptografadaEVinculo() {
        cadastro.sincronizar(new UsuariosConfigurados(PROFESSORA, ALUNO, null));

        Usuario professora = usuarioRepository.findByLogin("ana").orElseThrow();
        Usuario aluno = usuarioRepository.findByLogin("beto").orElseThrow(); // login sem espaço e minúsculo

        assertThat(professora.getPerfis()).containsExactly(Perfil.PROFESSOR);
        assertThat(aluno.getPerfis()).containsExactly(Perfil.ALUNO);
        assertThat(aluno.getNome()).isEqualTo("Beto"); // sem nome configurado, usa o login
        assertThat(aluno.getSenha()).startsWith("{bcrypt}").doesNotContain("senha-do-beto");
        assertThat(passwordEncoder.matches("senha-do-beto", aluno.getSenha())).isTrue();
        assertThat(professorDoAluno("beto")).isEqualTo(professora.getId());
    }

    @Test
    void contaCriadaConsegueEntrar() throws Exception {
        cadastro.sincronizar(new UsuariosConfigurados(PROFESSORA, ALUNO, null));

        mvc.perform(post("/api/login").param("login", "ana").param("senha", "senha-da-ana").with(comTokenCsrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.perfis[0]").value("PROFESSOR"));
    }

    @Test
    void rodarDeNovoNaoDuplicaNemTrocaASenhaQueNaoMudou() {
        cadastro.sincronizar(new UsuariosConfigurados(PROFESSORA, ALUNO, null));
        String hashAntes = usuarioRepository.findByLogin("beto").orElseThrow().getSenha();

        cadastro.sincronizar(new UsuariosConfigurados(PROFESSORA, ALUNO, null));

        assertThat(usuarioRepository.count()).isEqualTo(2);
        assertThat(usuarioRepository.findByLogin("beto").orElseThrow().getSenha()).isEqualTo(hashAntes);
    }

    @Test
    void atualizaSenhaENomeQueMudaram() {
        cadastro.sincronizar(new UsuariosConfigurados(PROFESSORA, ALUNO, null));

        cadastro.sincronizar(new UsuariosConfigurados(PROFESSORA, new Conta("Roberto", "beto", "senha-nova"), null));

        Usuario aluno = usuarioRepository.findByLogin("beto").orElseThrow();
        assertThat(aluno.getNome()).isEqualTo("Roberto");
        assertThat(passwordEncoder.matches("senha-nova", aluno.getSenha())).isTrue();
        assertThat(passwordEncoder.matches("senha-do-beto", aluno.getSenha())).isFalse();
    }

    @Test
    void semNadaConfiguradoNaoCriaNinguem() {
        cadastro.sincronizar(new UsuariosConfigurados(null, new Conta(null, "  ", null), null));

        assertThat(usuarioRepository.count()).isZero();
    }

    @Test
    void contaSemSenhaImpedeOAppDeSubirENaoGravaNada() {
        UsuariosConfigurados config = new UsuariosConfigurados(PROFESSORA, new Conta("Beto", "beto", " "), null);

        assertThatThrownBy(() -> cadastro.sincronizar(config))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("app.usuarios.aluno.senha");
        assertThat(usuarioRepository.count()).isZero(); // a professora, criada antes do erro, foi desfeita
    }

    @Test
    void mesmoLoginParaOsDoisEhRecusado() {
        UsuariosConfigurados config = new UsuariosConfigurados(PROFESSORA, new Conta("Ana", "ANA", "outra"), null);

        assertThatThrownBy(() -> cadastro.sincronizar(config))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("mesmo login");
    }

    @Test
    void segundoAlunoTambemFicaVinculadoAProfessora() {
        cadastro.sincronizar(new UsuariosConfigurados(PROFESSORA, ALUNO, new Conta("Carla", "carla", "senha-da-carla")));

        Usuario professora = usuarioRepository.findByLogin("ana").orElseThrow();
        Usuario carla = usuarioRepository.findByLogin("carla").orElseThrow();
        assertThat(carla.getPerfis()).containsExactly(Perfil.ALUNO);
        assertThat(professorDoAluno("beto")).isEqualTo(professora.getId());
        assertThat(professorDoAluno("carla")).isEqualTo(professora.getId());
    }

    @Test
    void segundoAlunoComOMesmoLoginDoPrimeiroEhRecusado() {
        UsuariosConfigurados config = new UsuariosConfigurados(PROFESSORA, ALUNO, new Conta("Outro", "BETO", "outra"));

        assertThatThrownBy(() -> cadastro.sincronizar(config))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("mesmo login");
        assertThat(usuarioRepository.count()).isZero();
    }

    @Test
    void loginQueJaExisteComOutroPerfilEhRecusado() {
        usuarioRepository.save(new Usuario("Beto", "beto", passwordEncoder.encode("x"), Set.of(Perfil.PROFESSOR)));

        assertThatThrownBy(() -> cadastro.sincronizar(new UsuariosConfigurados(null, ALUNO, null)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("outro perfil");
    }

    @Test
    void contaNaoMostraASenhaNoToString() {
        assertThat(ALUNO.toString()).doesNotContain("senha-do-beto");
    }

    private Long professorDoAluno(String login) {
        return jdbc.queryForObject("select professor_id from usuario where login = ?", Long.class, login);
    }
}
