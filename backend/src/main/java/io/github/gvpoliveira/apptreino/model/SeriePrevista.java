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

/** Série que a professora prescreveu: tipo, faixa de repetições, carga e quantas "sobram" no fim. */
@Entity
public class SeriePrevista {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private ExercicioTreino exercicioTreino;

    private int ordem;

    // STRING grava o nome ("TRABALHO"). O padrão (ORDINAL) gravaria a posição no enum,
    // e reordenar o enum um dia trocaria o significado dos dados já salvos.
    @Enumerated(EnumType.STRING)
    private TipoSerie tipo;

    private int repsMin;

    private int repsMax;

    /** Em kg. Nulo quando não há carga (ex.: peso do corpo). */
    private Double carga;

    /** Repetições que deveriam sobrar no fim da série (opcional). */
    private Integer sobraAlvo;

    protected SeriePrevista() {
    }

    SeriePrevista(ExercicioTreino exercicioTreino, int ordem, TipoSerie tipo, int repsMin, int repsMax,
                  Double carga, Integer sobraAlvo) {
        this.exercicioTreino = exercicioTreino;
        this.ordem = ordem;
        this.tipo = tipo;
        this.repsMin = repsMin;
        this.repsMax = repsMax;
        this.carga = carga;
        this.sobraAlvo = sobraAlvo;
    }

    /**
     * O aluno fez mais carga do que a professora estipulou: a nova carga vira o estipulado,
     * e o próximo treino já sugere ela. Só séries de trabalho com carga (aquecimento varia
     * de um dia pro outro, e série sem carga não tem o que subir). Carga menor não muda nada.
     */
    public void progredirCarga(double feita) {
        if (tipo == TipoSerie.TRABALHO && carga != null && feita > carga) {
            carga = feita;
        }
    }

    /**
     * Desfaz a subida de carga que um treino causou, quando o aluno corrige ou exclui esse treino
     * no histórico (ex.: digitou 120 no lugar de 12). Volta pra carga que valia antes dele, mas só
     * se a carga prevista ainda for a que esse treino colocou. Se a professora mudou a carga depois,
     * ou se outro treino subiu de novo, a carga atual fica: quem decidiu por último vale.
     *
     * @param cargaFeita   a carga que o aluno registrou naquele treino
     * @param cargaDaquele a carga prevista naquele dia, antes do treino (a cópia na série feita)
     */
    public void desfazerProgressao(double cargaFeita, Double cargaDaquele) {
        boolean aqueleTreinoSubiu = cargaDaquele != null && cargaFeita > cargaDaquele;
        boolean aindaEhAQueSubiu = carga != null && carga == cargaFeita;
        if (tipo == TipoSerie.TRABALHO && aqueleTreinoSubiu && aindaEhAQueSubiu) {
            carga = cargaDaquele;
        }
    }

    // Só a edição do treino (ExercicioTreino.editarSeries) muda a série: no lugar, com o mesmo id
    void editar(int ordem, TipoSerie tipo, int repsMin, int repsMax, Double carga, Integer sobraAlvo) {
        this.ordem = ordem;
        this.tipo = tipo;
        this.repsMin = repsMin;
        this.repsMax = repsMax;
        this.carga = carga;
        this.sobraAlvo = sobraAlvo;
    }

    public Long getId() {
        return id;
    }

    public ExercicioTreino getExercicioTreino() {
        return exercicioTreino;
    }

    public int getOrdem() {
        return ordem;
    }

    public TipoSerie getTipo() {
        return tipo;
    }

    public int getRepsMin() {
        return repsMin;
    }

    public int getRepsMax() {
        return repsMax;
    }

    public Double getCarga() {
        return carga;
    }

    public Integer getSobraAlvo() {
        return sobraAlvo;
    }
}
