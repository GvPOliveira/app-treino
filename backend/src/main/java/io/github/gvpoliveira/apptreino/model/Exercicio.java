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

    /**
     * Exercício medido em tempo (prancha, equilíbrio). As séries guardam segundos nos campos de
     * repetições: a faixa prevista vira "30 a 45 s" e o que o aluno fez, os segundos que aguentou.
     * Assim a evolução e a sugestão de progresso funcionam igual (mais segundos é evoluir).
     */
    private boolean porTempo;

    protected Exercicio() {
    }

    public Exercicio(String nome, String grupoMuscular, boolean cargaPorHalter) {
        this(nome, grupoMuscular, cargaPorHalter, false);
    }

    public Exercicio(String nome, String grupoMuscular, boolean cargaPorHalter, boolean porTempo) {
        this.nome = nome;
        this.grupoMuscular = grupoMuscular;
        this.cargaPorHalter = cargaPorHalter;
        this.porTempo = porTempo;
    }

    /**
     * Correção no catálogo. Vale também pro que já foi registrado: marcar "por tempo" faz os números
     * já anotados aparecerem como segundos (que é o que eles eram, se o exercício é por tempo).
     */
    public void editar(String nome, String grupoMuscular, boolean cargaPorHalter, boolean porTempo) {
        this.nome = nome;
        this.grupoMuscular = grupoMuscular;
        this.cargaPorHalter = cargaPorHalter;
        this.porTempo = porTempo;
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

    public boolean isPorTempo() {
        return porTempo;
    }
}
