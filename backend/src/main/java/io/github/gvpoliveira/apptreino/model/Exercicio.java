package io.github.gvpoliveira.apptreino.model;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;

/** Exercício do catálogo (ex.: "Supino reto com barra"). Os treinos apontam pra cá. */
@Entity
public class Exercicio {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String nome;

    private String grupoMuscular;

    /** Se a carga é anotada por halter (12 kg = 12 kg em cada mão). */
    private boolean cargaPorHalter;

    protected Exercicio() {
    }

    public Exercicio(String nome, String grupoMuscular, boolean cargaPorHalter) {
        this.nome = nome;
        this.grupoMuscular = grupoMuscular;
        this.cargaPorHalter = cargaPorHalter;
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getGrupoMuscular() {
        return grupoMuscular;
    }

    public boolean isCargaPorHalter() {
        return cargaPorHalter;
    }
}
