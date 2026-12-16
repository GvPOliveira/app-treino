package io.github.gvpoliveira.apptreino.model;

import io.github.gvpoliveira.apptreino.model.enums.LocalDor;
import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.OrderColumn;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Um treino feito pelo aluno num dia: séries, cardio, observação e dor. */
@Entity
public class Sessao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Usuario aluno;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Treino treino;

    /** Dia do treino, no fuso de São Paulo. */
    private LocalDate data;

    private String observacao;

    /** De 0 (sem dor) a 10. Nulo quando o aluno não informou. */
    private Integer dorNivel;

    @ElementCollection
    @CollectionTable(name = "sessao_dor_local", joinColumns = @JoinColumn(name = "sessao_id"))
    @Column(name = "local_dor")
    @Enumerated(EnumType.STRING)
    private Set<LocalDor> dorLocais = new HashSet<>();

    private String dorOutroLocal;

    /** Momento exato do registro (o "data" acima é o dia que conta pro aluno). */
    private Instant registradaEm;

    /** Identificador gerado pelo celular: impede gravar duas vezes o mesmo treino. Nulo em treinos antigos. */
    private UUID idCliente;

    @OneToMany(mappedBy = "sessao", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<SerieFeita> series = new ArrayList<>();

    // Cardio não tem identidade própria: só existe dentro da sessão (por isso é @Embeddable, não @Entity)
    @ElementCollection
    @CollectionTable(name = "sessao_cardio", joinColumns = @JoinColumn(name = "sessao_id"))
    @OrderColumn(name = "ordem")
    private List<Cardio> cardios = new ArrayList<>();

    protected Sessao() {
    }

    public Sessao(Usuario aluno, Treino treino, LocalDate data, Instant registradaEm, String observacao) {
        this(aluno, treino, data, registradaEm, observacao, null);
    }

    public Sessao(Usuario aluno, Treino treino, LocalDate data, Instant registradaEm, String observacao,
                  UUID idCliente) {
        this.idCliente = idCliente;
        this.aluno = aluno;
        this.treino = treino;
        this.data = data;
        this.registradaEm = registradaEm;
        this.observacao = observacao;
    }

    /** Registra uma série feita, guardando junto uma cópia do que estava previsto. */
    public SerieFeita registrarSerie(SeriePrevista prevista, double carga, int reps, Integer sobra) {
        SerieFeita feita = new SerieFeita(this, prevista, carga, reps, sobra);
        series.add(feita);
        return feita;
    }

    public void adicionarCardio(Cardio cardio) {
        cardios.add(cardio);
    }

    /** Nível 0 é "sem dor": nesse caso os locais são ignorados. */
    public void registrarDor(int nivel, Set<LocalDor> locais, String outroLocal) {
        this.dorNivel = nivel;
        this.dorLocais.clear();
        if (nivel > 0) {
            this.dorLocais.addAll(locais);
            this.dorOutroLocal = outroLocal;
        } else {
            this.dorOutroLocal = null;
        }
    }

    // ---------- Correção pelo histórico ----------

    /**
     * As séries do treino que não estão nesta sessão, na ordem do treino: o aluno finalizou antes
     * de marcar, ou pulou. É o treino como está agora: se a professora editou depois, valem as séries novas.
     */
    public List<SeriePrevista> seriesNaoFeitas() {
        Set<Long> feitas = new HashSet<>();
        for (SerieFeita serie : series) {
            if (serie.getSeriePrevista() != null) {
                feitas.add(serie.getSeriePrevista().getId());
            }
        }
        return treino.getExercicios().stream()
                .flatMap(exercicio -> exercicio.getSeries().stream())
                .filter(prevista -> !feitas.contains(prevista.getId()))
                .toList();
    }

    /**
     * Tira uma série que o aluno marcou sem ter feito. O orphanRemoval apaga ela do banco.
     * Se ela é do último treino com essa série, a carga prevista volta pra que valia antes dele.
     */
    public void removerSerie(SerieFeita serie, boolean doUltimoTreino) {
        if (doUltimoTreino) {
            serie.voltarCargaPrevista();
        }
        series.remove(serie);
    }

    public void trocarCardios(List<Cardio> novos) {
        cardios.clear();
        cardios.addAll(novos);
    }

    public void corrigirObservacao(String observacao) {
        this.observacao = observacao;
    }

    public Long getId() {
        return id;
    }

    public Usuario getAluno() {
        return aluno;
    }

    public Treino getTreino() {
        return treino;
    }

    public LocalDate getData() {
        return data;
    }

    public String getObservacao() {
        return observacao;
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

    public Instant getRegistradaEm() {
        return registradaEm;
    }

    public List<SerieFeita> getSeries() {
        return Collections.unmodifiableList(series);
    }

    public List<Cardio> getCardios() {
        return Collections.unmodifiableList(cardios);
    }
}
