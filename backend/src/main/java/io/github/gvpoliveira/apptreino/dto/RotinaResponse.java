package io.github.gvpoliveira.apptreino.dto;

import io.github.gvpoliveira.apptreino.model.enums.Dificuldade;
import io.github.gvpoliveira.apptreino.model.enums.Objetivo;
import io.github.gvpoliveira.apptreino.model.enums.TipoDivisao;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

/** A rotina como a professora vê: dados, treinos e como o aluno está nela. */
public record RotinaResponse(
        Long id,
        String nome,
        Objetivo objetivo,
        Dificuldade dificuldade,
        TipoDivisao tipoDivisao,
        int treinosPorSemana,
        int metaSemanal,
        String orientacoes,
        boolean ativa,
        LocalDate dataInicio,
        AlunoRef aluno,
        List<TreinoDaRotina> treinos) {

    /** {@code diaSemana} só nas rotinas DIA_DA_SEMANA. {@code proximo}: o que o aluno vai fazer agora. */
    public record TreinoDaRotina(Long id, String letra, String nome, DayOfWeek diaSemana, int totalExercicios,
                                 int totalSeries, LocalDate ultimaData, boolean proximo) {
    }
}
