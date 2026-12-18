package io.github.gvpoliveira.apptreino.dto;

import io.github.gvpoliveira.apptreino.model.enums.LocalCorrida;
import io.github.gvpoliveira.apptreino.model.enums.LocalDor;
import io.github.gvpoliveira.apptreino.model.enums.TipoCorrida;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

/**
 * Corpo de POST /api/aluno/corridas e de PUT /api/aluno/corridas/{id}.
 * <p>
 * As faixas pegam erro de digitação (5 km que virou 50), como nas medidas. O que depende do
 * banco (a corrida prevista é do plano atual? já foi feita?) fica no CorridaService.
 */
public record CorridaRequest(
        /* A corrida do plano que esta cumpre. Nula numa corrida avulsa. */
        Long previstaId,

        @NotNull(message = "Informe a data da corrida.")
        LocalDate data,

        @NotNull(message = "Escolha o tipo da corrida.")
        TipoCorrida tipo,

        @NotNull(message = "Escolha onde foi a corrida.")
        LocalCorrida local,

        @NotNull(message = "Informe a distância.")
        @DecimalMin(value = "0.1", message = "A distância vai de 0,1 a 100 km.")
        @DecimalMax(value = "100", message = "A distância vai de 0,1 a 100 km.")
        Double distanciaKm,

        @NotNull(message = "Informe o tempo.")
        @Min(value = 60, message = "O tempo vai de 1 minuto a 10 horas.")
        @Max(value = 36000, message = "O tempo vai de 1 minuto a 10 horas.")
        Integer duracaoSeg,

        @Min(value = 1, message = "O esforço vai de 1 a 10.")
        @Max(value = 10, message = "O esforço vai de 1 a 10.")
        Integer esforco,

        @Min(value = 0, message = "A dor vai de 0 a 10.")
        @Max(value = 10, message = "A dor vai de 0 a 10.")
        Integer dorNivel,

        List<@NotNull LocalDor> dorLocais,

        @Size(max = 60, message = "O outro local de dor pode ter no máximo 60 caracteres.")
        String dorOutroLocal,

        @Min(value = 0, message = "A dor no dia seguinte vai de 0 a 10.")
        @Max(value = 10, message = "A dor no dia seguinte vai de 0 a 10.")
        Integer dorDiaSeguinte,

        @Size(max = 1000, message = "A observação pode ter no máximo 1000 caracteres.")
        String observacao) {

    /** Pace fora disso quase sempre é erro de digitação na distância ou no tempo. */
    static final int PACE_MAIS_RAPIDO = 150;
    static final int PACE_MAIS_LENTO = 1200;

    public CorridaRequest {
        dorLocais = dorLocais == null ? List.of() : dorLocais;
    }

    @AssertTrue(message = "O pace ficou fora do normal (entre 2:30 e 20:00 por km). Confira a distância e o tempo.")
    public boolean isPacePlausivel() {
        if (distanciaKm == null || duracaoSeg == null || distanciaKm <= 0) {
            return true; // as outras regras já reclamam
        }
        double pace = duracaoSeg / distanciaKm;
        return pace >= PACE_MAIS_RAPIDO && pace <= PACE_MAIS_LENTO;
    }
}
