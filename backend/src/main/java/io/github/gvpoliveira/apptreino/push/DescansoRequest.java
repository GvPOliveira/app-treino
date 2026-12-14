package io.github.gvpoliveira.apptreino.push;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Começou um descanso: avise daqui a {@code segundos}. */
public record DescansoRequest(
        @NotNull(message = "Informe o tempo de descanso.")
        @Min(value = 1, message = "O descanso vai de 1 a 900 segundos.")
        @Max(value = 900, message = "O descanso vai de 1 a 900 segundos.")
        Integer segundos,

        /* Ex.: "Série 2 de Supino reto com barra" */
        @NotBlank(message = "Informe o texto do aviso.")
        @Size(max = 120, message = "O texto do aviso pode ter no máximo 120 caracteres.")
        String proximo,

        /* Treino aberto, pra notificação voltar pra ele ao tocar */
        Long treinoId) {
}
