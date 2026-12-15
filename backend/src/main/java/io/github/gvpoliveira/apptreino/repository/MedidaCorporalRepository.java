package io.github.gvpoliveira.apptreino.repository;

import io.github.gvpoliveira.apptreino.model.MedidaCorporal;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface MedidaCorporalRepository extends JpaRepository<MedidaCorporal, Long> {

    /** Todas as medições do aluno, da mais nova pra mais antiga. */
    List<MedidaCorporal> findByAlunoIdOrderByDataDesc(Long alunoId);

    Optional<MedidaCorporal> findByAlunoIdAndData(Long alunoId, LocalDate data);
}
