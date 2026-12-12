package io.github.gvpoliveira.apptreino.repository;

import io.github.gvpoliveira.apptreino.model.Rotina;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RotinaRepository extends JpaRepository<Rotina, Long> {

    // O Spring Data monta a consulta pelo nome do método:
    // "where aluno.id = ? and ativa = true"
    Optional<Rotina> findByAlunoIdAndAtivaTrue(Long alunoId);
}
