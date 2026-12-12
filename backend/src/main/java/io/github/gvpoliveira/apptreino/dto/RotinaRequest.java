package io.github.gvpoliveira.apptreino.dto;

import io.github.gvpoliveira.apptreino.model.enums.Dificuldade;
import io.github.gvpoliveira.apptreino.model.enums.Objetivo;
import io.github.gvpoliveira.apptreino.model.enums.TipoDivisao;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Criar ou editar uma rotina. Na edição, a divisão não pode mudar. */
public record RotinaRequest(
        @NotBlank(message = "Dê um nome pra rotina.")
        @Size(max = 100, message = "O nome da rotina pode ter no máximo 100 caracteres.")
        String nome,

        @NotNull(message = "Escolha o objetivo.")
        Objetivo objetivo,

        @NotNull(message = "Escolha a dificuldade.")
        Dificuldade dificuldade,

        @NotNull(message = "Escolha a divisão dos treinos.")
        TipoDivisao tipoDivisao,

        // Por dia da semana, a meta vem dos dias com treino; o número só é exigido em sequência
        @Min(value = 1, message = "Os treinos por semana vão de 1 a 7.")
        @Max(value = 7, message = "Os treinos por semana vão de 1 a 7.")
        Integer treinosPorSemana,

        @Size(max = 2000, message = "As orientações podem ter no máximo 2000 caracteres.")
        String orientacoes) {

    @AssertTrue(message = "Informe quantos treinos por semana.")
    public boolean isMetaInformada() {
        return tipoDivisao != TipoDivisao.SEQUENCIA || treinosPorSemana != null;
    }
}
