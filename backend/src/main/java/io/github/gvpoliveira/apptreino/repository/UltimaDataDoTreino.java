package io.github.gvpoliveira.apptreino.repository;

import java.time.LocalDate;

/** Resultado de consulta: a última vez que o aluno fez cada treino. */
public record UltimaDataDoTreino(Long treinoId, LocalDate data) {
}
