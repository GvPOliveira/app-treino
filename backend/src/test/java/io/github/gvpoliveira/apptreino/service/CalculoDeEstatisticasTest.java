package io.github.gvpoliveira.apptreino.service;

import io.github.gvpoliveira.apptreino.dto.AlunoRef;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.EvolucaoExercicio;
import io.github.gvpoliveira.apptreino.dto.Periodo;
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
import java.util.ArrayList;
import java.util.List;

import static io.github.gvpoliveira.apptreino.model.enums.TipoSerie.AQUECIMENTO;
import static io.github.gvpoliveira.apptreino.model.enums.TipoSerie.TRABALHO;
import static org.assertj.core.api.Assertions.assertThat;

/** As regras das estatísticas, sem banco: estagnação, exercício sem carga e aquecimento fora das contas. */
class CalculoDeEstatisticasTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 10);

    private Treino treino;
    private ExercicioTreino supino;  // aquecimento + 1 de trabalho (8–10)
    private ExercicioTreino prancha; // 1 de trabalho sem carga (repetições = segundos, por exemplo)
    private final List<Sessao> sessoes = new ArrayList<>();

    @BeforeEach
    void montarTreino() {
        Rotina rotina = new Rotina(null, null, "Rotina", Objetivo.HIPERTROFIA, Dificuldade.INICIANTE,
                TipoDivisao.SEQUENCIA, 3, null, HOJE.minusMonths(6));
        treino = rotina.adicionarTreino("A", "Treino A", null);
        supino = treino.adicionarExercicio(new Exercicio("Supino", "Peito", false), 90, null)
                .adicionarSerie(AQUECIMENTO, 12, 15, 20.0, null)
                .adicionarSerie(TRABALHO, 8, 10, 40.0, 2);
        prancha = treino.adicionarExercicio(new Exercicio("Prancha", "Core", false), 60, null)
                .adicionarSerie(TRABALHO, 30, 60, null, null);
    }

    @Test
    void cargaQueSobeZeraAContagemDeTreinosParados() {
        treinou(1, 40, 30);
        treinou(2, 40, 30);
        treinou(3, 42, 30); // subiu aqui
        treinou(4, 42, 30);
        treinou(5, 41, 30);

        assertThat(calcular().atencao().estagnados()).isEmpty(); // 3 treinos desde a subida

        treinou(6, 42, 30);
        var estagnados = calcular().atencao().estagnados();
        assertThat(estagnados).hasSize(1);
        assertThat(estagnados.getFirst().treinos()).isEqualTo(4);
        assertThat(estagnados.getFirst().carga()).isEqualTo(42);
    }

    @Test
    void exercicioSemCargaEvoluiEmRepeticoesENuncaContaComoParado() {
        treinou(1, 40, 30);
        treinou(2, 42, 40);
        treinou(3, 44, 40);
        treinou(4, 46, 45);

        EvolucaoExercicio evolucao = calcular().exercicios().stream()
                .filter(e -> e.nome().equals("Prancha")).findFirst().orElseThrow();
        assertThat(evolucao.semCarga()).isTrue();
        assertThat(evolucao.variacao()).isEqualTo(15.0);
        assertThat(evolucao.recorde().reps()).isEqualTo(45);
        assertThat(calcular().atencao().estagnados()).isEmpty();
    }

    @Test
    void aquecimentoNaoEntraNaEvolucao() {
        Sessao sessao = new Sessao(null, treino, HOJE.minusDays(1), Instant.now(), null);
        sessao.registrarSerie(supino.getSeries().get(0), 60, 15, null); // aquecimento pesado
        sessao.registrarSerie(supino.getSeries().get(1), 40, 10, 2);
        sessoes.add(sessao);

        EvolucaoExercicio evolucao = calcular().exercicios().getFirst();
        assertThat(evolucao.pontos().getFirst().carga()).isEqualTo(40);
        assertThat(evolucao.recorde().carga()).isEqualTo(40);
    }

    /** Registra um treino; {@code dia} conta do mais antigo (1 é o primeiro). */
    private void treinou(int dia, double cargaDoSupino, int repsDaPrancha) {
        Sessao sessao = new Sessao(null, treino, HOJE.minusDays(30 - dia), Instant.now(), null);
        sessao.registrarSerie(supino.getSeries().get(0), 20, 12, null);
        sessao.registrarSerie(supino.getSeries().get(1), cargaDoSupino, 10, 2);
        sessao.registrarSerie(prancha.getSeries().getFirst(), 0, repsDaPrancha, null);
        sessoes.add(sessao);
    }

    private EstatisticasResponse calcular() {
        return CalculoDeEstatisticas.calcular(new AlunoRef(1L, "Beto"), sessoes, 3, Periodo.TUDO, HOJE);
    }
}
