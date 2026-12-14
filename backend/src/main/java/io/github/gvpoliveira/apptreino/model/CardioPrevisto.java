package io.github.gvpoliveira.apptreino.model;

import io.github.gvpoliveira.apptreino.model.enums.MomentoCardio;
import io.github.gvpoliveira.apptreino.model.enums.TipoCardio;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/**
 * Cardio que a professora coloca no treino. Como o cardio da sessão, não tem identidade
 * própria (é @Embeddable): só existe dentro do treino e é trocado inteiro quando ela edita.
 */
@Embeddable
public class CardioPrevisto {

    @Enumerated(EnumType.STRING)
    private MomentoCardio momento;

    @Enumerated(EnumType.STRING)
    private TipoCardio tipo;

    private int minutos;
    private Double velocidadeKmh;
    private Double inclinacao;
    private Integer nivel;
    private Double distanciaKm;
    private String observacao;

    protected CardioPrevisto() {
    }

    public CardioPrevisto(MomentoCardio momento, TipoCardio tipo, int minutos, Double velocidadeKmh,
                          Double inclinacao, Integer nivel, Double distanciaKm, String observacao) {
        this.momento = momento;
        this.tipo = tipo;
        this.minutos = minutos;
        this.velocidadeKmh = velocidadeKmh;
        this.inclinacao = inclinacao;
        this.nivel = nivel;
        this.distanciaKm = distanciaKm;
        this.observacao = observacao;
    }

    public MomentoCardio getMomento() {
        return momento;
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

    public String getObservacao() {
        return observacao;
    }
}
