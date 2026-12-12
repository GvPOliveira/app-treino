package io.github.gvpoliveira.apptreino.dto;

/** Corpo de toda resposta de erro da API: { "mensagem": "texto para mostrar ao usuário" }. */
public record ErroResponse(String mensagem) {
}
