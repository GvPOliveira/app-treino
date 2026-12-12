package io.github.gvpoliveira.apptreino.repository;

import io.github.gvpoliveira.apptreino.model.Rotina;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface RotinaRepository extends JpaRepository<Rotina, Long> {

    // O Spring Data monta a consulta pelo nome do método:
    // "where aluno.id = ? and ativa = true"
    Optional<Rotina> findByAlunoIdAndAtivaTrue(Long alunoId);

    /** As rotinas ativas dos alunos desta professora. */
    List<Rotina> findByAlunoProfessorIdAndAtivaTrue(Long professorId);

    /** A rotina só se o aluno dela for desta professora. */
    @Query("""
            select r from Rotina r
            where r.id = :rotinaId
              and r.aluno.professor.id = :professorId
            """)
    Optional<Rotina> buscarDaProfessora(Long rotinaId, Long professorId);
}
