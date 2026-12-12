package io.github.gvpoliveira.apptreino.repository;

import io.github.gvpoliveira.apptreino.model.Treino;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface TreinoRepository extends JpaRepository<Treino, Long> {

    /**
     * Busca o treino só se ele for da rotina ativa do aluno. É assim que o aluno
     * fica impedido de abrir o treino de outra pessoa trocando o id na URL.
     */
    @Query("""
            select t from Treino t
            where t.id = :treinoId
              and t.rotina.aluno.id = :alunoId
              and t.rotina.ativa = true
            """)
    Optional<Treino> buscarDaRotinaAtiva(Long treinoId, Long alunoId);

    /** O treino só se for de um aluno desta professora. */
    @Query("""
            select t from Treino t
            where t.id = :treinoId
              and t.rotina.aluno.professor.id = :professorId
            """)
    Optional<Treino> buscarDaProfessora(Long treinoId, Long professorId);
}
