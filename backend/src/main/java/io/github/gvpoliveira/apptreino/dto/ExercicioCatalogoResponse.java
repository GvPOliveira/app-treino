package io.github.gvpoliveira.apptreino.dto;

import io.github.gvpoliveira.apptreino.model.Exercicio;

/** Um exercício do catálogo. */
public record ExercicioCatalogoResponse(Long id, String nome, String grupoMuscular, boolean cargaPorHalter,
                                        boolean porTempo) {

    public static ExercicioCatalogoResponse de(Exercicio exercicio) {
        return new ExercicioCatalogoResponse(exercicio.getId(), exercicio.getNome(), exercicio.getGrupoMuscular(),
                exercicio.isCargaPorHalter(), exercicio.isPorTempo());
    }
}
