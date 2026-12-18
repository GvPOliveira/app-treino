package io.github.gvpoliveira.apptreino.model;

import io.github.gvpoliveira.apptreino.model.enums.LocalCorrida;
import io.github.gvpoliveira.apptreino.model.enums.LocalDor;
import io.github.gvpoliveira.apptreino.model.enums.TipoCorrida;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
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

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Uma corrida feita pelo aluno: o resumo que o relógio ou o Strava mostram (distância e tempo),
 * mais o que só ele sabe dizer (esforço e dor). O pace não é guardado: sai da conta tempo ÷ distância.
 */
@Entity
public class Corrida {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Usuario aluno;

    /** A corrida do plano que esta cumpre. Nula numa corrida avulsa, ou se a professora tirou a prevista do plano. */
    @ManyToOne(fetch = FetchType.LAZY)
    private CorridaPrevista prevista;

    private LocalDate data;

    @Enumerated(EnumType.STRING)
    private TipoCorrida tipo;

    @Enumerated(EnumType.STRING)
    private LocalCorrida local;

    private double distanciaKm;

    private int duracaoSeg;

    /** Esforço percebido, de 1 (muito leve) a 10 (máximo). Opcional. */
    private Integer esforco;

    /** De 0 (sem dor) a 10. Nulo quando o aluno não informou. */
    private Integer dorNivel;

    @ElementCollection
    @CollectionTable(name = "corrida_dor_local", joinColumns = @JoinColumn(name = "corrida_id"))
    @Column(name = "local_dor")
    @Enumerated(EnumType.STRING)
    private Set<LocalDor> dorLocais = new HashSet<>();

    private String dorOutroLocal;

    /**
     * Dor na manhã seguinte, de 0 a 10. É o que separa o incômodo normal de um sinal de alerta:
     * dor que piora no dia seguinte pede segurar o volume.
     */
    private Integer dorDiaSeguinte;

    private String observacao;

    private Instant criadoEm;

    protected Corrida() {
    }

    public Corrida(Usuario aluno, Instant criadoEm) {
        this.aluno = aluno;
        this.criadoEm = criadoEm;
    }

    /** Os dados da corrida, como vieram da tela. Na correção, vale o que veio, inteiro. */
    public record Dados(CorridaPrevista prevista, LocalDate data, TipoCorrida tipo, LocalCorrida local,
                        double distanciaKm, int duracaoSeg, Integer esforco, Integer dorNivel, Set<LocalDor> dorLocais,
                        String dorOutroLocal, Integer dorDiaSeguinte, String observacao) {
    }

    public void registrar(Dados dados) {
        this.prevista = dados.prevista();
        this.data = dados.data();
        this.tipo = dados.tipo();
        this.local = dados.local();
        this.distanciaKm = dados.distanciaKm();
        this.duracaoSeg = dados.duracaoSeg();
        this.esforco = dados.esforco();
        this.dorNivel = dados.dorNivel();
        this.dorLocais.clear();
        // Nível 0 (ou não informado) é "sem dor": os locais não valem
        boolean comDor = dados.dorNivel() != null && dados.dorNivel() > 0;
        if (comDor) {
            this.dorLocais.addAll(dados.dorLocais());
        }
        this.dorOutroLocal = comDor && dados.dorLocais().contains(LocalDor.OUTRO) ? dados.dorOutroLocal() : null;
        this.dorDiaSeguinte = dados.dorDiaSeguinte();
        this.observacao = dados.observacao();
    }

    /** Segundos por km. */
    public int paceSeg() {
        return (int) Math.round(duracaoSeg / distanciaKm);
    }

    public Long getId() {
        return id;
    }

    public CorridaPrevista getPrevista() {
        return prevista;
    }

    public LocalDate getData() {
        return data;
    }

    public TipoCorrida getTipo() {
        return tipo;
    }

    public LocalCorrida getLocal() {
        return local;
    }

    public double getDistanciaKm() {
        return distanciaKm;
    }

    public int getDuracaoSeg() {
        return duracaoSeg;
    }

    public Integer getEsforco() {
        return esforco;
    }

    public Integer getDorNivel() {
        return dorNivel;
    }

    public Set<LocalDor> getDorLocais() {
        return Collections.unmodifiableSet(dorLocais);
    }

    public String getDorOutroLocal() {
        return dorOutroLocal;
    }

    public Integer getDorDiaSeguinte() {
        return dorDiaSeguinte;
    }

    public String getObservacao() {
        return observacao;
    }
}
