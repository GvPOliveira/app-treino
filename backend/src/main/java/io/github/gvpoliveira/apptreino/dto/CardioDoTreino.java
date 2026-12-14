package io.github.gvpoliveira.apptreino.dto;

import io.github.gvpoliveira.apptreino.model.CardioPrevisto;
import io.github.gvpoliveira.apptreino.model.enums.MomentoCardio;
import io.github.gvpoliveira.apptreino.model.enums.TipoCardio;

/** Um cardio do treino, como a professora montou. Usado na edição (professora) e na execução (aluno). */
public record CardioDoTreino(MomentoCardio momento, TipoCardio tipo, int minutos, Double velocidadeKmh,
                             Double inclinacao, Integer nivel, Double distanciaKm, String observacao) {

    public static CardioDoTreino de(CardioPrevisto c) {
        return new CardioDoTreino(c.getMomento(), c.getTipo(), c.getMinutos(), c.getVelocidadeKmh(),
                c.getInclinacao(), c.getNivel(), c.getDistanciaKm(), c.getObservacao());
    }
}
