package io.github.gvpoliveira.apptreino.dto;

import jakarta.validation.constraints.Size;

public record AnotacoesRequest(
        @Size(max = 2000, message = "As anotações podem ter no máximo 2000 caracteres.")
        String anotacoes) {
}
