package io.github.gvpoliveira.apptreino.repository;

import io.github.gvpoliveira.apptreino.model.Exercicio;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ExercicioRepository extends JpaRepository<Exercicio, Long> {

    Optional<Exercicio> findByNome(String nome);

    /** Catálogo por grupo muscular e, dentro do grupo, por nome. */
    List<Exercicio> findAllByOrderByGrupoMuscularAscNomeAsc();

    /** "Supino" e "supino" contam como o mesmo nome. */
    boolean existsByNomeIgnoreCase(String nome);

    /** Na edição: outro exercício (não este) com o mesmo nome. */
    boolean existsByNomeIgnoreCaseAndIdNot(String nome, Long id);
}
