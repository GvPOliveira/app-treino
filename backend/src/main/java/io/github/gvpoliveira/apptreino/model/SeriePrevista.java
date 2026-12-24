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
     * A carga prevista acompanha a do último treino, pra cima ou pra baixo: a professora sugere a
     * carga de partida, e depois quem decide é o aluno (ele sobe quando bate o máximo da faixa, e
     * às vezes a sugestão dela estava alta demais). O próximo treino já sugere a carga da última vez.
     * <p>
     * Vale pro aquecimento também: sem isso, ele não sabia com quanto tinha aquecido da última vez.
     * (Estatísticas, "pode subir a carga" e o aviso de carga mudada pra professora só olham as séries
     * de trabalho.) A série que a professora deixou sem carga (às vezes ela não sabe quanto o aluno
     * usa) passa a acompanhar quando ele registra uma carga; com 0 (peso do corpo: prancha, barra
     * fixa), ela continua sem carga.
     */
    public void acompanharCarga(double feita) {
        if (carga != null || feita > 0) {
            carga = feita;
        }
    }

    /**
     * O último treino com esta série foi corrigido ou excluído no histórico: a carga prevista, que
     * veio dele, passa a ser {@code nova} (a carga corrigida, ou a que valia antes dele).
     * <p>
     * Só se ela ainda for a que esse treino colocou. Se a professora mudou a carga depois, a dela
     * fica: quem decidiu por último vale. Quem garante que o treino é o último é quem chama
     * (ver SessaoRepository.seriesComTreinoDepois).
     *
     * @param registrada a carga que o treino tinha registrado
     * @param nova       a carga que a prevista deve ter agora
     */
    public void trocarCargaDoUltimoTreino(double registrada, Double nova) {
        if (carga != null && nova != null && carga == registrada) {
            carga = nova;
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
