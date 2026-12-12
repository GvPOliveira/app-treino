package io.github.gvpoliveira.apptreino.service;

import io.github.gvpoliveira.apptreino.dto.ResumoSessao.SubirCarga;
import io.github.gvpoliveira.apptreino.model.Exercicio;
import io.github.gvpoliveira.apptreino.model.ExercicioTreino;
import io.github.gvpoliveira.apptreino.model.Rotina;
import io.github.gvpoliveira.apptreino.model.SeriePrevista;
import io.github.gvpoliveira.apptreino.model.Sessao;
import io.github.gvpoliveira.apptreino.model.Treino;
import io.github.gvpoliveira.apptreino.model.enums.Dificuldade;
import io.github.gvpoliveira.apptreino.model.enums.Objetivo;
import io.github.gvpoliveira.apptreino.model.enums.TipoDivisao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static io.github.gvpoliveira.apptreino.model.enums.TipoSerie.AQUECIMENTO;
import static io.github.gvpoliveira.apptreino.model.enums.TipoSerie.TRABALHO;
import static org.assertj.core.api.Assertions.assertThat;

/** Teste unitário puro: monta os objetos na mão, sem Spring e sem banco. */
class SugestaoDeCargaTest {

    private ExercicioTreino supino;   // aquecimento 20 kg + 2 de trabalho 40 kg, 8 a 10
    private ExercicioTreino crucifixo; // 1 de trabalho 12 kg, 10 a 12
    private Sessao sessao;

    @BeforeEach
    void montarTreino() {
        Rotina rotina = new Rotina(null, null, "Rotina", Objetivo.HIPERTROFIA, Dificuldade.INICIANTE,
                TipoDivisao.SEQUENCIA, 3, null, LocalDate.now());
        Treino treino = rotina.adicionarTreino("A", "Treino A", null);
        supino = treino.adicionarExercicio(new Exercicio("Supino", "Peito", false), 90, null)
                .adicionarSerie(AQUECIMENTO, 12, 15, 20.0, null)
                .adicionarSerie(TRABALHO, 8, 10, 40.0, 2)
                .adicionarSerie(TRABALHO, 8, 10, 40.0, 2);
        crucifixo = treino.adicionarExercicio(new Exercicio("Crucifixo", "Peito", true), 60, null)
                .adicionarSerie(TRABALHO, 10, 12, 12.0, null);
        sessao = new Sessao(null, treino, LocalDate.now(), Instant.now(), null);
    }

    @Test
    void maximoDaFaixaEmTodasAsSeriesDeTrabalhoComACargaPrevistaEstaPronto() {
        registrar(supino, 0, 20, 5);  // aquecimento fraco não conta
        registrar(supino, 1, 40, 10);
        registrar(supino, 2, 42, 11);

        assertThat(SugestaoDeCarga.prontosPraSubir(sessao.getSeries()))
                .containsExactly(new SubirCarga("Supino", 40, 10)); // a menor carga usada
    }

    @Test
    void umaSerieAbaixoDoMaximoNaoEstaPronto() {
        registrar(supino, 1, 40, 10);
        registrar(supino, 2, 40, 9);

        assertThat(SugestaoDeCarga.prontosPraSubir(sessao.getSeries())).isEmpty();
    }

    @Test
    void cargaAbaixoDaPrevistaNaoEstaPronto() {
        registrar(supino, 1, 35, 10);
        registrar(supino, 2, 35, 10);

        assertThat(SugestaoDeCarga.prontosPraSubir(sessao.getSeries())).isEmpty();
    }

    @Test
    void cadaExercicioEhAvaliadoSeparadoNaOrdemEmQueFoiFeito() {
        registrar(crucifixo, 0, 12, 12);
        registrar(supino, 1, 40, 8);
        registrar(supino, 2, 40, 8);

        assertThat(SugestaoDeCarga.prontosPraSubir(sessao.getSeries()))
                .extracting(SubirCarga::exercicio)
                .containsExactly("Crucifixo");
    }

    @Test
    void soAquecimentoNaoGeraSugestao() {
        registrar(supino, 0, 20, 15);

        assertThat(SugestaoDeCarga.prontosPraSubir(sessao.getSeries())).isEmpty();
    }

    private void registrar(ExercicioTreino exercicio, int indiceDaSerie, double carga, int reps) {
        List<SeriePrevista> series = exercicio.getSeries();
        sessao.registrarSerie(series.get(indiceDaSerie), carga, reps, null);
    }
}
