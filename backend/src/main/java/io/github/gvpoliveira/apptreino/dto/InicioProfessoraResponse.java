package io.github.gvpoliveira.apptreino.dto;

import java.util.List;

/** Início da professora: quantos alunos ela tem e os treinos que eles registraram por último. */
public record InicioProfessoraResponse(int totalAlunos, List<ResumoSessao> ultimosTreinos) {
}
