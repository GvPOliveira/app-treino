package io.github.gvpoliveira.apptreino.repository;

import java.time.LocalDate;

/** Resultado de consulta: a última data em que cada aluno treinou. */
public record UltimaDataDoAluno(Long alunoId, LocalDate data) {
}
