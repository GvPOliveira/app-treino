package io.github.gvpoliveira.apptreino.repository;

import io.github.gvpoliveira.apptreino.model.Exercicio;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ExercicioRepository extends JpaRepository<Exercicio, Long> {

    Optional<Exercicio> findByNome(String nome);
}
