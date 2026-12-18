package io.github.gvpoliveira.apptreino.repository;

import io.github.gvpoliveira.apptreino.model.PlanoCorrida;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PlanoCorridaRepository extends JpaRepository<PlanoCorrida, Long> {

    /** O plano ativo do aluno, já com as corridas previstas (uma consulta só). */
    @EntityGraph(attributePaths = "corridas")
    Optional<PlanoCorrida> findByAlunoIdAndAtivoTrue(Long alunoId);
}
