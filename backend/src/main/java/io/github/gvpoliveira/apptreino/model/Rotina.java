package io.github.gvpoliveira.apptreino.model;

import io.github.gvpoliveira.apptreino.model.enums.Dificuldade;
import io.github.gvpoliveira.apptreino.model.enums.Objetivo;
import io.github.gvpoliveira.apptreino.model.enums.TipoDivisao;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Conjunto de treinos que a professora monta pra um aluno (ex.: "Rotina de dezembro", treinos A, B e C). */
@Entity
public class Rotina {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Usuario aluno;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Usuario professor;

    private String nome;

    @Enumerated(EnumType.STRING)
    private Objetivo objetivo;

    @Enumerated(EnumType.STRING)
    private Dificuldade dificuldade;

    @Enumerated(EnumType.STRING)
    private TipoDivisao tipoDivisao;

    private int treinosPorSemana;

    private String orientacoes;

    /** A partir de quando a rotina vale. Dias antes disso nunca contam como falta. */
    private LocalDate dataInicio;

    private boolean ativa = true;

    // A rotina é "dona" dos treinos: salvar a rotina salva os treinos (cascade),
    // e tirar um treino da lista apaga ele do banco (orphanRemoval).
    @OneToMany(mappedBy = "rotina", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("ordem")
    private List<Treino> treinos = new ArrayList<>();

    protected Rotina() {
    }

    public Rotina(Usuario aluno, Usuario professor, String nome, Objetivo objetivo, Dificuldade dificuldade,
                  TipoDivisao tipoDivisao, int treinosPorSemana, String orientacoes, LocalDate dataInicio) {
        this.aluno = aluno;
        this.professor = professor;
        this.nome = nome;
        this.objetivo = objetivo;
        this.dificuldade = dificuldade;
        this.tipoDivisao = tipoDivisao;
        this.treinosPorSemana = treinosPorSemana;
        this.orientacoes = orientacoes;
        this.dataInicio = dataInicio;
    }

    /**
     * Adiciona um treino no fim da rotina.
     *
     * @param diaSemana dia fixo do treino nas rotinas DIA_DA_SEMANA; nulo nas rotinas SEQUENCIA
     */
    public Treino adicionarTreino(String letra, String nome, DayOfWeek diaSemana) {
        Treino treino = new Treino(this, treinos.size() + 1, letra, nome, diaSemana);
        treinos.add(treino);
        return treino;
    }

    public Long getId() {
        return id;
    }

    public Usuario getAluno() {
        return aluno;
    }

    public Usuario getProfessor() {
        return professor;
    }

    public String getNome() {
        return nome;
    }

    public Objetivo getObjetivo() {
        return objetivo;
    }

    public Dificuldade getDificuldade() {
        return dificuldade;
    }

    public TipoDivisao getTipoDivisao() {
        return tipoDivisao;
    }

    public int getTreinosPorSemana() {
        return treinosPorSemana;
    }

    public String getOrientacoes() {
        return orientacoes;
    }

    public LocalDate getDataInicio() {
        return dataInicio;
    }

    public boolean isAtiva() {
        return ativa;
    }

    /** Lista só de leitura: pra mudar os treinos, use os métodos da rotina. */
    public List<Treino> getTreinos() {
        return Collections.unmodifiableList(treinos);
    }
}
