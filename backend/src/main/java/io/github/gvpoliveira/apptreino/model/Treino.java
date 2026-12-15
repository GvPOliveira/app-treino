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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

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

    /** Um exercício como a professora mandou na edição. {@code id} nulo quer dizer exercício novo. */
    public record DadosExercicio(Long id, Exercicio exercicio, Integer descansoSegundos, String observacao,
                                 List<ExercicioTreino.DadosSerie> series) {
    }

    /**
     * Os exercícios passam a ser exatamente estes, nesta ordem. Mesma regra das séries
     * ({@link ExercicioTreino#editarSeries}): o que já existe é atualizado no lugar e mantém o id;
     * o que não veio sai do banco, com as séries (cascade).
     * <p>
     * Um exercício só continua o mesmo se continuar apontando pro mesmo exercício do catálogo:
     * trocar Supino por Leg press é outro exercício, e as séries antigas não valem pra ele.
     * <p>
     * O histórico do aluno não muda: cada série feita guarda uma cópia do previsto, e se a
     * série prevista sair, o banco só apaga o vínculo (serie_prevista_id fica nulo).
     */
    public void editarExercicios(List<DadosExercicio> dados) {
        Map<Long, ExercicioTreino> atuais = new HashMap<>();
        for (ExercicioTreino exercicio : exercicios) {
            atuais.put(exercicio.getId(), exercicio);
        }

        List<ExercicioTreino> novos = new ArrayList<>();
        for (DadosExercicio d : dados) {
            int ordem = novos.size() + 1;
            ExercicioTreino exercicio = d.id() == null ? null : atuais.remove(d.id());
            if (exercicio != null && !Objects.equals(exercicio.getExercicio().getId(), d.exercicio().getId())) {
                exercicio = null; // trocou o exercício do catálogo: o antigo sai e entra um novo
            }
            if (exercicio == null) {
                exercicio = new ExercicioTreino(this, d.exercicio(), ordem, d.descansoSegundos(), d.observacao());
            } else {
                exercicio.editar(ordem, d.descansoSegundos(), d.observacao());
            }
            exercicio.editarSeries(d.series());
            novos.add(exercicio);
        }
        exercicios.clear();
        exercicios.addAll(novos);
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
