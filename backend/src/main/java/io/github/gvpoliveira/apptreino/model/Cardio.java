package io.github.gvpoliveira.apptreino.model;

import io.github.gvpoliveira.apptreino.model.enums.TipoCardio;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/** Cardio feito na sessão. Velocidade ou distância: pelo menos uma das duas vem preenchida. */
@Embeddable
public class Cardio {

    @Enumerated(EnumType.STRING)
    private TipoCardio tipo;

    private int minutos;

    private Double velocidadeKmh;

    private Double distanciaKm;

    protected Cardio() {
    }

    public Cardio(TipoCardio tipo, int minutos, Double velocidadeKmh, Double distanciaKm) {
        this.tipo = tipo;
        this.minutos = minutos;
        this.velocidadeKmh = velocidadeKmh;
        this.distanciaKm = distanciaKm;
    }

    public TipoCardio getTipo() {
        return tipo;
    }

    public int getMinutos() {
        return minutos;
    }

    public Double getVelocidadeKmh() {
        return velocidadeKmh;
    }

    public Double getDistanciaKm() {
        return distanciaKm;
    }
}
