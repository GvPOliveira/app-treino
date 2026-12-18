package io.github.gvpoliveira.apptreino.model;

import io.github.gvpoliveira.apptreino.model.enums.TipoCorrida;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * O plano de corrida que a professora monta pro aluno, dividido em semanas. A semana 1 começa na
 * segunda-feira da data de início, então as semanas do plano batem com as semanas do calendário.
 * <p>
 * Cada aluno tem no máximo um plano ativo (o banco garante). Encerrar não apaga: as corridas
 * feitas continuam ligadas às corridas previstas daquele plano.
 */
@Entity
public class PlanoCorrida {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Usuario aluno;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Usuario professor;

    private String nome;

    private String objetivo;

    /** Sempre uma segunda-feira. */
    private LocalDate dataInicio;

    /** Quantas semanas o plano tem. Fica guardado porque a última semana pode não ter corrida (descanso). */
    private int semanas;

    private boolean ativo = true;

    private Instant criadoEm;

    @OneToMany(mappedBy = "plano", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("semana, ordem")
    private List<CorridaPrevista> corridas = new ArrayList<>();

    protected PlanoCorrida() {
    }

    public PlanoCorrida(Usuario aluno, Usuario professor, Instant criadoEm) {
        this.aluno = aluno;
        this.professor = professor;
        this.criadoEm = criadoEm;
    }

    /** Qualquer dia da semana de início vale: o plano começa na segunda-feira daquela semana. */
    public void editar(String nome, String objetivo, LocalDate inicio, int semanas) {
        this.nome = nome;
        this.objetivo = objetivo;
        this.dataInicio = segundaDaSemana(inicio);
        this.semanas = semanas;
    }

    /** Uma corrida prevista como veio da tela. id é nulo quando a corrida é nova; diaSemana, quando não tem dia. */
    public record DadosCorrida(Long id, int semana, DayOfWeek diaSemana, TipoCorrida tipo, Integer duracaoMin,
                               Double distanciaKm, Integer paceDeSeg, Integer paceAteSeg, String descricao) {
    }

    /**
     * A ordem das corridas dentro da semana: pelo dia (segunda primeiro) e, sem dia, no fim. Empate
     * (dois no mesmo dia, ou os dois sem dia) fica na ordem em que veio, porque o sorted de uma
     * lista é estável.
     */
    private static final Comparator<DadosCorrida> ORDEM_NA_SEMANA = Comparator
            .comparingInt(DadosCorrida::semana)
            .thenComparing(DadosCorrida::diaSemana, Comparator.nullsLast(Comparator.naturalOrder()));

    /**
     * Troca as corridas do plano pelas que vieram, mantendo o id das que continuam (o mesmo jeito
     * da edição do treino de musculação). Assim, editar o plano não desfaz o "feita" das corridas
     * que o aluno já registrou. Uma corrida que saiu do plano deixa de existir, e a corrida feita
     * que apontava pra ela continua no histórico, só sem a ligação. Dentro da semana, as corridas
     * ficam na ordem dos dias (ver ORDEM_NA_SEMANA), seja qual for a ordem em que vieram.
     */
    public void editarCorridas(List<DadosCorrida> dados) {
        Map<Long, CorridaPrevista> atuais = new HashMap<>();
        for (CorridaPrevista corrida : corridas) {
            atuais.put(corrida.getId(), corrida);
        }

        List<CorridaPrevista> novas = new ArrayList<>();
        Map<Integer, Integer> ordemNaSemana = new HashMap<>();
        for (DadosCorrida d : dados.stream().sorted(ORDEM_NA_SEMANA).toList()) {
            int ordem = ordemNaSemana.merge(d.semana(), 1, Integer::sum);
            CorridaPrevista corrida = d.id() == null ? null : atuais.remove(d.id());
            if (corrida == null) {
                corrida = new CorridaPrevista(this);
            }
            corrida.editar(d.semana(), ordem, d.diaSemana(), d.tipo(), d.duracaoMin(), d.distanciaKm(),
                    d.paceDeSeg(), d.paceAteSeg(), d.descricao());
            novas.add(corrida);
        }
        corridas.clear();
        corridas.addAll(novas);
    }

    public void encerrar() {
        this.ativo = false;
    }

    /**
     * Em que semana do plano cai esse dia. Pode dar 0 ou menos (o plano ainda não começou) ou passar
     * do total (o plano já acabou): quem chama decide o que mostrar.
     */
    public int semanaDe(LocalDate dia) {
        return (int) Math.floorDiv(ChronoUnit.DAYS.between(dataInicio, dia), 7) + 1;
    }

    /** A segunda-feira em que começa a semana do plano. */
    public LocalDate inicioDaSemana(int semana) {
        return dataInicio.plusWeeks(semana - 1L);
    }

    public static LocalDate segundaDaSemana(LocalDate dia) {
        return dia.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    public Long getId() {
        return id;
    }

    public Usuario getAluno() {
        return aluno;
    }

    public String getNome() {
        return nome;
    }

    public String getObjetivo() {
        return objetivo;
    }

    public LocalDate getDataInicio() {
        return dataInicio;
    }

    public int getSemanas() {
        return semanas;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public List<CorridaPrevista> getCorridas() {
        return Collections.unmodifiableList(corridas);
    }
}
