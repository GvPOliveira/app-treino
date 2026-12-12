package io.github.gvpoliveira.apptreino.model;

import io.github.gvpoliveira.apptreino.model.enums.TipoSerie;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Um exercício dentro de um treino: aponta pro exercício do catálogo e guarda
 * o que é próprio deste treino (ordem, descanso, observação e séries).
 * O mesmo exercício do catálogo pode aparecer em vários treinos com séries diferentes.
 */
@Entity
public class ExercicioTreino {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Treino treino;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Exercicio exercicio;

    private int ordem;

    private Integer descansoSegundos;

    private String observacao;

    @OneToMany(mappedBy = "exercicioTreino", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("ordem")
    private List<SeriePrevista> series = new ArrayList<>();

    protected ExercicioTreino() {
    }

    ExercicioTreino(Treino treino, Exercicio exercicio, int ordem, Integer descansoSegundos, String observacao) {
        this.treino = treino;
        this.exercicio = exercicio;
        this.ordem = ordem;
        this.descansoSegundos = descansoSegundos;
        this.observacao = observacao;
    }

    /** Adiciona uma série no fim. Devolve o próprio exercício pra encadear: .adicionarSerie(...).adicionarSerie(...) */
    public ExercicioTreino adicionarSerie(TipoSerie tipo, int repsMin, int repsMax, Double carga, Integer sobraAlvo) {
        series.add(new SeriePrevista(this, series.size() + 1, tipo, repsMin, repsMax, carga, sobraAlvo));
        return this;
    }

    public Long getId() {
        return id;
    }

    public Treino getTreino() {
        return treino;
    }

    public Exercicio getExercicio() {
        return exercicio;
    }

    public int getOrdem() {
        return ordem;
    }

    public Integer getDescansoSegundos() {
        return descansoSegundos;
    }

    public String getObservacao() {
        return observacao;
    }

    public List<SeriePrevista> getSeries() {
        return Collections.unmodifiableList(series);
    }
}
