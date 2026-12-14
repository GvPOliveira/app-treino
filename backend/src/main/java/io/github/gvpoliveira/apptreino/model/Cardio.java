package io.github.gvpoliveira.apptreino.model;

import io.github.gvpoliveira.apptreino.model.enums.TipoCardio;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/**
 * Cardio feito na sessão. Só o tempo é obrigatório: os outros campos dependem do
 * aparelho (velocidade e inclinação na esteira, nível na escada, distância na rua...).
 */
@Embeddable
public class Cardio {

    @Enumerated(EnumType.STRING)
    private TipoCardio tipo;

    private int minutos;
    private Double velocidadeKmh;
    private Double inclinacao;
    private Integer nivel;
    private Double distanciaKm;

    protected Cardio() {
    }

    public Cardio(TipoCardio tipo, int minutos, Double velocidadeKmh, Double inclinacao, Integer nivel,
                  Double distanciaKm) {
        this.tipo = tipo;
        this.minutos = minutos;
        this.velocidadeKmh = velocidadeKmh;
        this.inclinacao = inclinacao;
        this.nivel = nivel;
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

    public Double getInclinacao() {
        return inclinacao;
    }

    public Integer getNivel() {
        return nivel;
    }

    public Double getDistanciaKm() {
        return distanciaKm;
    }
}
