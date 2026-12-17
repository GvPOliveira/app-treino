package io.github.gvpoliveira.apptreino.repository;

import io.github.gvpoliveira.apptreino.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByLogin(String login);

    /** Os alunos desta professora, em ordem alfabética. */
    List<Usuario> findByProfessorIdOrderByNomeAsc(Long professorId);

    /** O aluno só se ele for desta professora: é o que impede ver o aluno de outra trocando o id. */
    Optional<Usuario> findByIdAndProfessorId(Long id, Long professorId);

    /** Igual ao de cima, quando só importa saber se o aluno é dela: o banco responde sem carregar o aluno. */
    boolean existsByIdAndProfessorId(Long id, Long professorId);
}
