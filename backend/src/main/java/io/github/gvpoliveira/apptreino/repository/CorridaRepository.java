package io.github.gvpoliveira.apptreino.repository;

import io.github.gvpoliveira.apptreino.model.Corrida;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CorridaRepository extends JpaRepository<Corrida, Long> {

    /**
     * Todas as corridas do aluno, da mais nova pra mais antiga, já com os locais de dor e a corrida
     * prevista (sem isso, seria uma consulta a mais por corrida).
     */
    @EntityGraph(attributePaths = {"dorLocais", "prevista"})
    List<Corrida> findByAlunoIdOrderByDataDescIdDesc(Long alunoId);

    Optional<Corrida> findByIdAndAlunoId(Long id, Long alunoId);

    /** A corrida que já cumpriu essa prevista, se tiver. */
    Optional<Corrida> findByPrevistaId(Long previstaId);
}
