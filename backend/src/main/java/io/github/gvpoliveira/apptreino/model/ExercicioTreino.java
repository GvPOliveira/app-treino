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
import java.util.HashMap;
import java.util.List;
import java.util.Map;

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

    /** Uma série como a professora mandou na edição. {@code id} nulo quer dizer série nova. */
    public record DadosSerie(Long id, TipoSerie tipo, int repsMin, int repsMax, Double carga, Integer sobraAlvo) {
    }

    /**
     * As séries passam a ser exatamente estas, nesta ordem:
     * <ul>
     *   <li>a que já existe (mesmo id) é atualizada no lugar e continua com o mesmo id;</li>
     *   <li>a sem id, ou com um id que não é deste exercício, entra como nova;</li>
     *   <li>a que não veio sai do banco (orphanRemoval).</li>
     * </ul>
     * Manter o id é o que deixa o aluno terminar um treino que começou antes de a professora
     * editar: o rascunho no celular e o treino guardado sem internet apontam pro id da série.
     */
    public void editarSeries(List<DadosSerie> dados) {
        Map<Long, SeriePrevista> atuais = new HashMap<>();
        for (SeriePrevista serie : series) {
            atuais.put(serie.getId(), serie);
        }

        List<SeriePrevista> novas = new ArrayList<>();
        for (DadosSerie d : dados) {
            int ordem = novas.size() + 1;
            // remove(): se o mesmo id vier duas vezes, a segunda vira série nova (e não a mesma série duas vezes)
            SeriePrevista serie = d.id() == null ? null : atuais.remove(d.id());
            if (serie == null) {
                serie = new SeriePrevista(this, ordem, d.tipo(), d.repsMin(), d.repsMax(), d.carga(), d.sobraAlvo());
            } else {
                serie.editar(ordem, d.tipo(), d.repsMin(), d.repsMax(), d.carga(), d.sobraAlvo());
            }
            novas.add(serie);
        }
        series.clear();
        series.addAll(novas);
    }

    // Só a edição do treino (Treino.editarExercicios) muda o exercício: no lugar, com o mesmo id
    void editar(int ordem, Integer descansoSegundos, String observacao) {
        this.ordem = ordem;
        this.descansoSegundos = descansoSegundos;
        this.observacao = observacao;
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
