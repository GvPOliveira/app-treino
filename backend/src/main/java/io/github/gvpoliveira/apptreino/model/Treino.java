package io.github.gvpoliveira.apptreino.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.OrderColumn;

import java.time.DayOfWeek;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Um treino da rotina (ex.: "Treino A: pernas"), com os exercícios em ordem. */
@Entity
public class Treino {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Rotina rotina;

    /** Posição na rotina: 1 = A, 2 = B... Define a sequência. */
    private int ordem;

    private String letra;

    private String nome;

    /** Dia fixo nas rotinas DIA_DA_SEMANA; nulo nas rotinas SEQUENCIA. */
    @Enumerated(EnumType.STRING)
    private DayOfWeek diaSemana;

    @OneToMany(mappedBy = "treino", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("ordem")
    private List<ExercicioTreino> exercicios = new ArrayList<>();

    // Cardio montado pela professora, na ordem em que ela colocou
    @ElementCollection
    @CollectionTable(name = "treino_cardio", joinColumns = @JoinColumn(name = "treino_id"))
    @OrderColumn(name = "ordem")
    private List<CardioPrevisto> cardios = new ArrayList<>();

    protected Treino() {
    }

    // Só a Rotina cria treinos (Rotina.adicionarTreino), por isso o construtor não é público
    Treino(Rotina rotina, int ordem, String letra, String nome, DayOfWeek diaSemana) {
        this.rotina = rotina;
        this.ordem = ordem;
        this.letra = letra;
        this.nome = nome;
        this.diaSemana = diaSemana;
    }

    public ExercicioTreino adicionarExercicio(Exercicio exercicio, Integer descansoSegundos, String observacao) {
        ExercicioTreino exercicioTreino =
                new ExercicioTreino(this, exercicio, exercicios.size() + 1, descansoSegundos, observacao);
        exercicios.add(exercicioTreino);
        return exercicioTreino;
    }

    public void editar(String nome, DayOfWeek diaSemana) {
        this.nome = nome;
        this.diaSemana = diaSemana;
    }

    /**
     * Tira todos os exercícios, pra montar o treino de novo do zero. As séries vão junto
     * (cascade). O histórico do aluno não muda: cada série feita guarda uma cópia do
     * previsto, e o banco só apaga o vínculo (serie_prevista_id fica nulo).
     */
    public void limparExercicios() {
        exercicios.clear();
    }

    /** Troca o cardio do treino pelo que veio (na edição ele é montado de novo, como os exercícios). */
    public void trocarCardios(List<CardioPrevisto> novos) {
        cardios.clear();
        cardios.addAll(novos);
    }

    public int totalExercicios() {
        return exercicios.size();
    }

    public int totalSeries() {
        return exercicios.stream().mapToInt(e -> e.getSeries().size()).sum();
    }

    public Long getId() {
        return id;
    }

    public Rotina getRotina() {
        return rotina;
    }

    public int getOrdem() {
        return ordem;
    }

    public String getLetra() {
        return letra;
    }

    public String getNome() {
        return nome;
    }

    public DayOfWeek getDiaSemana() {
        return diaSemana;
    }

    public List<ExercicioTreino> getExercicios() {
        return Collections.unmodifiableList(exercicios);
    }

    public List<CardioPrevisto> getCardios() {
        return Collections.unmodifiableList(cardios);
    }
}
