package io.github.gvpoliveira.apptreino.dto;

import io.github.gvpoliveira.apptreino.model.enums.TipoSerie;

import java.time.LocalDate;
import java.util.List;

/** Resposta de GET /api/aluno/treinos/{id}/execucao: o treino pronto pra executar. */
public record ExecucaoTreinoResponse(Long id, String letra, String nome, List<ExercicioDoTreino> exercicios,
                                     List<CardioDoTreino> cardios) {

    /** O id é o do exercício dentro do treino (ExercicioTreino), não o do catálogo. */
    /** {@code porTempo}: as séries são em segundos (repsMin, repsMax e as reps da última vez). */
    public record ExercicioDoTreino(Long id, int ordem, String nome, String grupoMuscular, boolean cargaPorHalter,
                                    boolean porTempo, Integer descansoSegundos, String observacao, UltimaExecucao ultimaExecucao,
                                    List<SerieDoTreino> series) {
    }

    /**
     * Só séries de trabalho: a maior carga e as repetições de cada série.
     * {@code podeSubirCarga}: nessa vez o aluno fez o máximo da faixa em todas as séries de trabalho.
     */
    public record UltimaExecucao(LocalDate data, double carga, List<Integer> reps, boolean podeSubirCarga) {
    }

    public record SerieDoTreino(Long id, int ordem, TipoSerie tipo, int repsMin, int repsMax, Double carga,
                                Integer sobraAlvo) {
    }
}
