package io.github.gvpoliveira.apptreino.model;

import io.github.gvpoliveira.apptreino.model.enums.TipoCorrida;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

import java.time.DayOfWeek;

/**
 * Uma corrida do plano: em que semana, de que tipo e o que fazer. Tempo, distância e pace são
 * opcionais, porque cada tipo pede uma coisa (um intervalado se descreve melhor em texto:
 * "6 x 2 min forte com 2 min de trote"). Pelo menos um dos três (tempo, distância ou descrição) vem.
 * O dia da semana também é opcional: sem ele, o aluno escolhe quando correr.
 */
@Entity
public class CorridaPrevista {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private PlanoCorrida plano;

    private int semana;

    /** Posição dentro da semana, começando em 1. Segue o dia: as corridas sem dia ficam no fim. */
    private int ordem;

    /** O dia em que a professora quer a corrida. Nulo quando ela deixa o aluno escolher. */
    @Enumerated(EnumType.STRING)
    private DayOfWeek diaSemana;

    @Enumerated(EnumType.STRING)
    private TipoCorrida tipo;

    private Integer duracaoMin;

    private Double distanciaKm;

    /** Faixa de pace em segundos por km (5:30/km = 330). Pode vir só um lado. */
    private Integer paceDeSeg;

    private Integer paceAteSeg;

    private String descricao;

    protected CorridaPrevista() {
    }

    CorridaPrevista(PlanoCorrida plano) {
        this.plano = plano;
    }

    void editar(int semana, int ordem, DayOfWeek diaSemana, TipoCorrida tipo, Integer duracaoMin,
                Double distanciaKm, Integer paceDeSeg, Integer paceAteSeg, String descricao) {
        this.semana = semana;
        this.ordem = ordem;
        this.diaSemana = diaSemana;
        this.tipo = tipo;
        this.duracaoMin = duracaoMin;
        this.distanciaKm = distanciaKm;
        this.paceDeSeg = paceDeSeg;
        this.paceAteSeg = paceAteSeg;
        this.descricao = descricao;
    }

    public Long getId() {
        return id;
    }

    public PlanoCorrida getPlano() {
        return plano;
    }

    public int getSemana() {
        return semana;
    }

    public int getOrdem() {
        return ordem;
    }

    public DayOfWeek getDiaSemana() {
        return diaSemana;
    }

    public TipoCorrida getTipo() {
        return tipo;
    }

    public Integer getDuracaoMin() {
        return duracaoMin;
    }

    public Double getDistanciaKm() {
        return distanciaKm;
    }

    public Integer getPaceDeSeg() {
        return paceDeSeg;
    }

    public Integer getPaceAteSeg() {
        return paceAteSeg;
    }

    public String getDescricao() {
        return descricao;
    }
}
