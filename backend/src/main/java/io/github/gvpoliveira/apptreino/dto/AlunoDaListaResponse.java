package io.github.gvpoliveira.apptreino.dto;

import java.time.LocalDate;

/** Um aluno na lista da professora. {@code rotina} e {@code ultimoTreino} podem ser nulos. */
public record AlunoDaListaResponse(Long id, String nome, String rotina, LocalDate ultimoTreino) {
}
