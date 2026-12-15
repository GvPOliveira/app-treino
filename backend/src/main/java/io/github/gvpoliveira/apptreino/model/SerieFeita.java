package io.github.gvpoliveira.apptreino.model;

import io.github.gvpoliveira.apptreino.model.enums.TipoSerie;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;

/**
 * Série que o aluno fez numa sessão.
 * <p>
 * Guarda uma cópia do previsto (campos "previsto...") porque a professora pode
 * editar o treino depois: o histórico tem que mostrar o que valia no dia.
 */
@Entity
public class SerieFeita {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Sessao sessao;

    /** Fica nulo se a série for apagada do treino depois; o histórico continua pela cópia abaixo. */
    @ManyToOne(fetch = FetchType.LAZY)
    private SeriePrevista seriePrevista;

    /** Exercício do catálogo. É por ele que se acha a "última vez", mesmo depois de trocar de rotina. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Exercicio exercicio;

    private double carga;

    private int reps;

    private Integer sobra;

    // ---------- Cópia do previsto no dia ----------

    private int previstoOrdem;

    @Enumerated(EnumType.STRING)
    private TipoSerie previstoTipo;

    private int previstoRepsMin;

    private int previstoRepsMax;

    private Double previstoCarga;

    private Integer previstoSobraAlvo;

    protected SerieFeita() {
    }

    // Só a Sessao cria séries feitas (Sessao.registrarSerie)
    SerieFeita(Sessao sessao, SeriePrevista prevista, double carga, int reps, Integer sobra) {
        this.sessao = sessao;
        this.seriePrevista = prevista;
        this.exercicio = prevista.getExercicioTreino().getExercicio();
        this.carga = carga;
        this.reps = reps;
        this.sobra = sobra;
        this.previstoOrdem = prevista.getOrdem();
        this.previstoTipo = prevista.getTipo();
        this.previstoRepsMin = prevista.getRepsMin();
        this.previstoRepsMax = prevista.getRepsMax();
        this.previstoCarga = prevista.getCarga();
        this.previstoSobraAlvo = prevista.getSobraAlvo();
    }

    /**
     * Corrige o que o aluno registrou. Se este é o último treino com essa série, a carga prevista
     * (que acompanha o último treino) é corrigida junto; num treino antigo, ela não muda.
     */
    public void corrigir(double carga, int reps, Integer sobra, boolean doUltimoTreino) {
        if (doUltimoTreino && seriePrevista != null) {
            seriePrevista.trocarCargaDoUltimoTreino(this.carga, carga);
        }
        this.carga = carga;
        this.reps = reps;
        this.sobra = sobra;
    }

    /**
     * A série vai sair do histórico e ela é do último treino com essa série: a carga prevista volta
     * pra que valia antes dele (a cópia guardada em previstoCarga).
     */
    public void voltarCargaPrevista() {
        if (seriePrevista != null) {
            seriePrevista.trocarCargaDoUltimoTreino(carga, previstoCarga);
        }
    }

    public Long getId() {
        return id;
    }

    public Sessao getSessao() {
        return sessao;
    }

    public SeriePrevista getSeriePrevista() {
        return seriePrevista;
    }

    public Exercicio getExercicio() {
        return exercicio;
    }

    public double getCarga() {
        return carga;
    }

    public int getReps() {
        return reps;
    }

    public Integer getSobra() {
        return sobra;
    }

    public int getPrevistoOrdem() {
        return previstoOrdem;
    }

    public TipoSerie getPrevistoTipo() {
        return previstoTipo;
    }

    public int getPrevistoRepsMin() {
        return previstoRepsMin;
    }

    public int getPrevistoRepsMax() {
        return previstoRepsMax;
    }

    public Double getPrevistoCarga() {
        return previstoCarga;
    }

    public Integer getPrevistoSobraAlvo() {
        return previstoSobraAlvo;
    }
}
