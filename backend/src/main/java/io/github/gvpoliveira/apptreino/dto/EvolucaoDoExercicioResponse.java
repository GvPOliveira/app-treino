package io.github.gvpoliveira.apptreino.dto;

import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.EvolucaoExercicio;

import java.time.LocalDate;

/**
 * A evolução de um exercício só, no período: o que a tela do exercício mostra.
 * {@code exercicio} é o mesmo item da lista de {@link EstatisticasResponse}, com as mesmas regras.
 */
public record EvolucaoDoExercicioResponse(
        AlunoRef aluno,
        Periodo periodo,
        LocalDate inicio,
        LocalDate fim,
        EvolucaoExercicio exercicio) {
}
