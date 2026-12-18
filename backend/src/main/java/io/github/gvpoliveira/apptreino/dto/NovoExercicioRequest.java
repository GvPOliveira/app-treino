package io.github.gvpoliveira.apptreino.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record NovoExercicioRequest(
        @NotBlank(message = "Dê um nome pro exercício.")
        @Size(max = 100, message = "O nome do exercício pode ter no máximo 100 caracteres.")
        String nome,

        @NotBlank(message = "Informe o grupo muscular.")
        @Size(max = 50, message = "O grupo muscular pode ter no máximo 50 caracteres.")
        String grupoMuscular,

        // Boolean (e não boolean): no Jackson 3, um primitivo que falta no JSON é recusado.
        // Assim o campo é opcional, e ausente vira false no construtor abaixo.
        Boolean cargaPorHalter,

        /* Medido em tempo (prancha, equilíbrio): as séries são em segundos. Opcional, como o de cima. */
        Boolean porTempo) {

    public NovoExercicioRequest {
        cargaPorHalter = Boolean.TRUE.equals(cargaPorHalter);
        porTempo = Boolean.TRUE.equals(porTempo);
    }
}
