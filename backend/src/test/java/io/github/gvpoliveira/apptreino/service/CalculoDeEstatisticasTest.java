package io.github.gvpoliveira.apptreino.service;

import io.github.gvpoliveira.apptreino.dto.AlunoRef;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.EvolucaoExercicio;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.Situacao;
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

/**
 * As regras das estatísticas, sem banco: a situação de cada exercício (evoluindo, sem progresso...),
 * exercício sem carga, aquecimento fora das contas, o período e os dias do calendário.
 */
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
    void passarDaMelhorSerieZeraAContagemDeTreinosSemProgresso() {
        treinou(1, 40, 30);
        treinou(2, 40, 31);
        treinou(3, 42, 32); // subiu aqui
        treinou(4, 42, 33);
        treinou(5, 41, 34); // baixou: não passa de 42 × 10

        assertThat(supino().situacao()).isEqualTo(Situacao.EVOLUINDO); // passou no 3, dentro do período
        assertThat(supino().treinosSemPassar()).isEqualTo(3); // o 3, o 4 e o 5
        assertThat(calcular().atencao().estagnados()).isEmpty();

        treinou(6, 42, 35); // voltou pros 42 × 10: ainda não passou
        assertThat(supino().situacao()).isEqualTo(Situacao.SEM_PROGRESSO);
        var estagnados = calcular().atencao().estagnados();
        assertThat(estagnados).hasSize(1);
        assertThat(estagnados.getFirst().exercicio()).isEqualTo("Supino");
        assertThat(estagnados.getFirst().treinos()).isEqualTo(4);
        assertThat(estagnados.getFirst().carga()).isEqualTo(42);
        assertThat(estagnados.getFirst().reps()).isEqualTo(10);
    }

    @Test
    void avisaQuandoOTreinoRendeMenosComAMesmaMelhorSerie() {
        ExercicioTreino inclinado = comDuasSeries("Supino inclinado");
        duasSeries(inclinado, 10, 10, 10);
        duasSeries(inclinado, 3, 10, 7); // a melhor série é a mesma: a situação sozinha não mostra a queda

        assertThat(calcular().exercicios().getFirst().situacao()).isEqualTo(Situacao.MANTENDO);
        var quedas = calcular().atencao().quedasDeVolume();
        assertThat(quedas).hasSize(1);
        assertThat(quedas.getFirst().exercicio()).isEqualTo("Supino inclinado");
        assertThat(quedas.getFirst().repsAntes()).isEqualTo(20);
        assertThat(quedas.getFirst().repsDepois()).isEqualTo(17);
        assertThat(quedas.getFirst().percentual()).isEqualTo(15);
    }

    @Test
    void naoAvisaQuedaPequenaNemQuandoAMelhorSerieMelhorou() {
        ExercicioTreino inclinado = comDuasSeries("Supino inclinado");
        duasSeries(inclinado, 17, 10, 10);
        duasSeries(inclinado, 10, 10, 9); // 5% a menos: variação normal
        assertThat(calcular().atencao().quedasDeVolume()).isEmpty();

        duasSeries(inclinado, 3, 12, 4); // rendeu menos no total, mas bateu o recorde
        assertThat(calcular().atencao().quedasDeVolume()).isEmpty();
    }

    private ExercicioTreino comDuasSeries(String nome) {
        return treino.adicionarExercicio(new Exercicio(nome, "Peito", true), 60, null)
                .adicionarSerie(TRABALHO, 8, 12, 18.0, 2)
                .adicionarSerie(TRABALHO, 8, 12, 18.0, 2);
    }

    private void duasSeries(ExercicioTreino exercicio, int diasAtras, int reps1, int reps2) {
        Sessao sessao = new Sessao(null, treino, HOJE.minusDays(diasAtras), Instant.EPOCH, null);
        sessao.registrarSerie(exercicio.getSeries().get(0), 18, reps1, null);
        sessao.registrarSerie(exercicio.getSeries().get(1), 18, reps2, null);
        sessoes.add(sessao);
    }

    @Test
    void subirRepeticoesNaMesmaCargaTambemEEvoluir() {
        // Dupla progressão: 40 kg o tempo todo, as repetições subindo
        supino(1, 40, 8);
        supino(2, 40, 9);
        supino(3, 40, 9);
        supino(4, 40, 10);

        EvolucaoExercicio supino = supino();
        assertThat(supino.situacao()).isEqualTo(Situacao.EVOLUINDO);
        assertThat(supino.treinosSemPassar()).isEqualTo(1);
        assertThat(supino.variacao()).isZero(); // em carga não mudou nada: por isso a situação olha as repetições
        assertThat(supino.recorde().reps()).isEqualTo(10);
        assertThat(supino.recorde().data()).isEqualTo(HOJE.minusDays(26));
        assertThat(supino.repsMin()).isEqualTo(8);
        assertThat(supino.repsMax()).isEqualTo(10);
        assertThat(calcular().atencao().estagnados()).isEmpty();
    }

    @Test
    void situacaoDeCadaExercicio() {
        supino(1, 40, 10);
        assertThat(supino().situacao()).isEqualTo(Situacao.NOVO);

        supino(2, 40, 10);
        supino(3, 40, 9); // menos repetições: não passou
        assertThat(supino().situacao()).isEqualTo(Situacao.MANTENDO);

        supino(4, 40, 10);
        assertThat(supino().situacao()).isEqualTo(Situacao.SEM_PROGRESSO);
        assertThat(supino().treinosSemPassar()).isEqualTo(4);

        supino(5, 42.5, 8); // mais carga, mesmo com menos repetições: passou
        assertThat(supino().situacao()).isEqualTo(Situacao.EVOLUINDO);
    }

    @Test
    void evoluirAntesDoPeriodoNaoContaComoEvoluindoNele() {
        supino(1, 40, 8);   // há 29 dias
        supino(2, 40, 10);  // há 28 dias: passou, mas fora das últimas 4 semanas
        supino(25, 40, 10);

        assertThat(supino(Periodo.SEMANAS_4).situacao()).isEqualTo(Situacao.MANTENDO);
        assertThat(supino(Periodo.MESES_3).situacao()).isEqualTo(Situacao.EVOLUINDO);
    }

    @Test
    void exercicioSemCargaEvoluiEmRepeticoes() {
        treinou(1, 40, 30);
        treinou(2, 42, 40);
        treinou(3, 44, 40);
        treinou(4, 46, 45);

        EvolucaoExercicio evolucao = prancha();
        assertThat(evolucao.semCarga()).isTrue();
        assertThat(evolucao.variacao()).isEqualTo(15.0);
        assertThat(evolucao.recorde().reps()).isEqualTo(45);
        assertThat(evolucao.situacao()).isEqualTo(Situacao.EVOLUINDO);
        assertThat(calcular().atencao().estagnados()).isEmpty();
    }

    @Test
    void exercicioSemCargaParadoNasRepeticoesTambemApareceNaAtencao() {
        for (int dia = 1; dia <= 4; dia++) {
            treinou(dia, 40 + dia, 40); // o supino sobe; a prancha fica nos 40
        }
        assertThat(prancha().situacao()).isEqualTo(Situacao.SEM_PROGRESSO);
        var estagnado = calcular().atencao().estagnados().getFirst();
        assertThat(estagnado.exercicio()).isEqualTo("Prancha");
        assertThat(estagnado.semCarga()).isTrue();
        assertThat(estagnado.reps()).isEqualTo(40);
    }

    @Test
    void oPeriodoComecaNoPrimeiroTreinoSeElForMaisNovo() {
        supino(27, 40, 10); // segunda-feira, há 3 dias
        supino(28, 40, 10);

        EstatisticasResponse tresMeses = calcular(Periodo.MESES_3);
        assertThat(tresMeses.inicio()).isEqualTo(HOJE.minusDays(3));
        assertThat(tresMeses.frequencia().semanas()).hasSize(1); // só esta semana, e não 14
        assertThat(tresMeses.frequencia().mediaPorSemana()).isEqualTo(2.0);

        // Com treino antes do período, ele fica inteiro
        supino(-100, 40, 10);
        assertThat(calcular(Periodo.SEMANAS_4).inicio()).isEqualTo(HOJE.minusWeeks(4).plusDays(1));
    }

    @Test
    void diasComTreinoParaOCalendario() {
        Treino treinoB = treino.getRotina().adicionarTreino("B", "Treino B", null);
        ExercicioTreino remada = treinoB.adicionarExercicio(new Exercicio("Remada", "Costas", false), 90, null)
                .adicionarSerie(TRABALHO, 8, 10, 30.0, 2);
        supino(20, 40, 10);
        Sessao tarde = new Sessao(null, treinoB, HOJE.minusDays(10), Instant.now(), null); // dois no mesmo dia
        tarde.registrarSerie(remada.getSeries().getFirst(), 30, 10, 2);
        sessoes.add(tarde);
        supino(25, 40, 10);

        var dias = calcular().frequencia().dias();
        assertThat(dias).hasSize(2);
        assertThat(dias.getFirst().data()).isEqualTo(HOJE.minusDays(10));
        assertThat(dias.getFirst().treinos()).extracting(r -> r.letra()).containsExactly("A", "B");
        assertThat(dias.get(1).treinos()).extracting(r -> r.nome()).containsExactly("Treino A");
    }

    @Test
    void exerciciosVemNaOrdemDaRotina() {
        Treino treinoB = treino.getRotina().adicionarTreino("B", "Treino B", null);
        ExercicioTreino remada = treinoB.adicionarExercicio(new Exercicio("Remada", "Costas", false), 90, null)
                .adicionarSerie(TRABALHO, 8, 10, 30.0, 2);
        Sessao b = new Sessao(null, treinoB, HOJE.minusDays(20), Instant.now(), null);
        b.registrarSerie(remada.getSeries().getFirst(), 30, 10, 2);
        sessoes.add(b);
        // No treino A, a prancha foi feita antes do supino, mas na rotina o supino vem primeiro
        Sessao a = new Sessao(null, treino, HOJE.minusDays(10), Instant.now(), null);
        a.registrarSerie(prancha.getSeries().getFirst(), 0, 40, null);
        a.registrarSerie(supino.getSeries().get(1), 40, 10, 2);
        sessoes.add(a);

        assertThat(calcular().exercicios()).extracting(EvolucaoExercicio::nome)
                .containsExactly("Supino", "Prancha", "Remada");
        assertThat(calcular().exercicios().getLast().treino().letra()).isEqualTo("B");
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

    /** Só o supino, com a carga e as repetições dadas na série de trabalho. */
    private void supino(int dia, double carga, int reps) {
        Sessao sessao = new Sessao(null, treino, HOJE.minusDays(30 - dia), Instant.now(), null);
        sessao.registrarSerie(supino.getSeries().get(1), carga, reps, 2);
        sessoes.add(sessao);
        sessoes.sort(java.util.Comparator.comparing(Sessao::getData)); // como vem do banco
    }

    private EvolucaoExercicio supino() {
        return supino(Periodo.TUDO);
    }

    private EvolucaoExercicio supino(Periodo periodo) {
        return exercicio(calcular(periodo), "Supino");
    }

    private EvolucaoExercicio prancha() {
        return exercicio(calcular(), "Prancha");
    }

    private static EvolucaoExercicio exercicio(EstatisticasResponse estatisticas, String nome) {
        return estatisticas.exercicios().stream().filter(e -> e.nome().equals(nome)).findFirst().orElseThrow();
    }

    private EstatisticasResponse calcular() {
        return calcular(Periodo.TUDO);
    }

    private EstatisticasResponse calcular(Periodo periodo) {
        return CalculoDeEstatisticas.calcular(new AlunoRef(1L, "Beto"), sessoes, 3, periodo, HOJE);
    }
}
