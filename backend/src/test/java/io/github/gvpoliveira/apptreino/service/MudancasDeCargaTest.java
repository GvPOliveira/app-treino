package io.github.gvpoliveira.apptreino.service;

import io.github.gvpoliveira.apptreino.dto.ResumoSessao.MudancaDeCarga;
import io.github.gvpoliveira.apptreino.model.Exercicio;
import io.github.gvpoliveira.apptreino.model.ExercicioTreino;
import io.github.gvpoliveira.apptreino.model.Rotina;
import io.github.gvpoliveira.apptreino.model.Sessao;
import io.github.gvpoliveira.apptreino.model.Treino;
import io.github.gvpoliveira.apptreino.model.enums.Dificuldade;
import io.github.gvpoliveira.apptreino.model.enums.Objetivo;
import io.github.gvpoliveira.apptreino.model.enums.TipoDivisao;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;

import static io.github.gvpoliveira.apptreino.model.enums.TipoSerie.AQUECIMENTO;
import static io.github.gvpoliveira.apptreino.model.enums.TipoSerie.TRABALHO;
import static org.assertj.core.api.Assertions.assertThat;

class MudancasDeCargaTest {

    private ExercicioTreino supino;    // aquecimento 20 kg + 2 de trabalho 40 kg
    private ExercicioTreino crucifixo; // 1 de trabalho 12 kg por halter
    private ExercicioTreino flexao;    // 1 de trabalho sem carga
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
        flexao = treino.adicionarExercicio(new Exercicio("Flexão", "Peito", false), 60, null)
                .adicionarSerie(TRABALHO, 10, 15, null, null);
        sessao = new Sessao(null, treino, LocalDate.now(), Instant.now(), null);
    }

    @Test
    void cargaMaiorQueAEstipuladaEmUmaSerieJaContaComAMaiorFeita() {
        registrar(supino, 1, 42, 10);
        registrar(supino, 2, 40, 9);

        assertThat(MudancasDeCarga.doTreino(sessao.getSeries()))
                .containsExactly(new MudancaDeCarga("Supino", false, 40, 42));
    }

    @Test
    void cargaMenorQueAPrevistaEmTodasAsSeriesBaixou() {
        registrar(supino, 1, 32.5, 10);
        registrar(supino, 2, 30, 10);

        assertThat(MudancasDeCarga.doTreino(sessao.getSeries()))
                .containsExactly(new MudancaDeCarga("Supino", false, 40, 32.5));
    }

    @Test
    void comAMaiorFeitaIgualAPrevistaNaoMudou() {
        registrar(supino, 1, 40, 10);
        registrar(supino, 2, 35, 10); // cansou na última: a maior ainda foi a prevista
        registrar(crucifixo, 0, 12, 12);

        assertThat(MudancasDeCarga.doTreino(sessao.getSeries())).isEmpty();
    }

    @Test
    void aquecimentoESerieSemCargaNaoContam() {
        registrar(supino, 0, 30, 12);
        registrar(flexao, 0, 10, 15);

        assertThat(MudancasDeCarga.doTreino(sessao.getSeries())).isEmpty();
    }

    @Test
    void cadaExercicioNaOrdemEmQueFoiFeito() {
        registrar(crucifixo, 0, 14, 10);
        registrar(supino, 1, 45, 8);

        assertThat(MudancasDeCarga.doTreino(sessao.getSeries()))
                .extracting(MudancaDeCarga::exercicio)
                .containsExactly("Crucifixo", "Supino");
    }

    private void registrar(ExercicioTreino exercicio, int indiceDaSerie, double carga, int reps) {
        sessao.registrarSerie(exercicio.getSeries().get(indiceDaSerie), carga, reps, null);
    }
}
