package io.github.gvpoliveira.apptreino.dto;

import io.github.gvpoliveira.apptreino.dto.NovaSessaoRequest.Cardio;
import io.github.gvpoliveira.apptreino.dto.NovaSessaoRequest.Dor;
import io.github.gvpoliveira.apptreino.dto.NovaSessaoRequest.SerieFeita;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Corpo de PUT /api/aluno/sessoes/{id}: o treino corrigido, inteiro.
 * <p>
 * As séries e os cardios passam a ser exatamente os que vierem: o que não vier sai do treino
 * (ex.: uma série marcada como feita sem ter sido). Em "novas" vêm as séries que o aluno fez e
 * não marcou (ex.: finalizou o treino antes da hora): só séries do treino que ainda não estão nele,
 * porque cada série feita aponta pra uma série prevista, e quem prevê é a professora.
 * <p>
 * As séries novas, o cardio e a dor têm as mesmas regras do registro, então os formatos são os mesmos.
 */
public record CorrecaoSessaoRequest(
        List<@NotNull @Valid Serie> series,

        List<@NotNull @Valid SerieFeita> novas,

        List<@NotNull @Valid Cardio> cardios,

        @Size(max = 1000, message = "A observação pode ter no máximo 1000 caracteres.")
        String observacao,

        @Valid
        Dor dor) {

    public CorrecaoSessaoRequest {
        series = series == null ? List.of() : series;
        novas = novas == null ? List.of() : novas;
        cardios = cardios == null ? List.of() : cardios;
    }

    @AssertTrue(message = "O treino precisa de pelo menos uma série ou um cardio. Pra apagar tudo, exclua o treino.")
    public boolean isSerieOuCardioInformado() {
        return !series.isEmpty() || !novas.isEmpty() || !cardios.isEmpty();
    }

    public record Serie(
            @NotNull(message = "Informe a série.")
            Long id,

            @NotNull(message = "Informe a carga de todas as séries.")
            @PositiveOrZero(message = "A carga não pode ser negativa.")
            @Max(value = 1000, message = "A carga pode ser de no máximo 1000 kg.")
            Double carga,

            @NotNull(message = "Informe as repetições de todas as séries.")
            @PositiveOrZero(message = "As repetições não podem ser negativas.")
            Integer reps,

            @PositiveOrZero(message = "As repetições que sobraram não podem ser negativas.")
            Integer sobra) {
    }
}
