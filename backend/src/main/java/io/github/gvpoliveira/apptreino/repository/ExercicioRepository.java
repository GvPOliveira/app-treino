package io.github.gvpoliveira.apptreino.repository;

import io.github.gvpoliveira.apptreino.model.Exercicio;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExercicioRepository extends JpaRepository<Exercicio, Long> {
}
