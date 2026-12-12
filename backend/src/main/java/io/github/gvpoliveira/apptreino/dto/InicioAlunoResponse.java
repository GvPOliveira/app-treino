package io.github.gvpoliveira.apptreino.dto;

import io.github.gvpoliveira.apptreino.model.enums.Objetivo;
import io.github.gvpoliveira.apptreino.model.enums.TipoDivisao;

import java.time.LocalDate;
import java.util.List;

/** Resposta de GET /api/aluno/inicio. Os records internos são as partes do JSON. */
public record InicioAlunoResponse(
        ProximoTreino proximoTreino,
        boolean treinouHoje,
        UltimoFeito ultimoFeito,
        Semana semana,
        RotinaResumo rotina) {

    public record ProximoTreino(Long id, String letra, String nome, int totalExercicios, int totalSeries) {
    }

    public record UltimoFeito(String letra, String nome, LocalDate data) {
    }

    public record RotinaResumo(Long id, String nome, Objetivo objetivo, TipoDivisao tipoDivisao,
                               String orientacoes, List<TreinoResumo> treinos) {
    }

    public record TreinoResumo(Long id, String letra, String nome, int totalExercicios, LocalDate ultimaData,
                               boolean proximo) {
    }
}
