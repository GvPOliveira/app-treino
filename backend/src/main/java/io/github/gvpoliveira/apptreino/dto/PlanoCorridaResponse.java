package io.github.gvpoliveira.apptreino.dto;

import io.github.gvpoliveira.apptreino.model.enums.TipoCorrida;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

/**
 * O plano de corrida, semana por semana, com o que já foi feito.
 * <p>
 * semanaAtual é a semana do plano em que cai hoje. Pode ser 0 ou menos (o plano ainda não
 * começou) ou passar de totalSemanas (o plano acabou): a tela decide o que mostrar.
 */
public record PlanoCorridaResponse(
        Long id,
        String nome,
        String objetivo,
        LocalDate dataInicio,
        LocalDate dataFim,
        int totalSemanas,
        int semanaAtual,
        List<SemanaDoPlano> semanas) {

    /** Uma semana do plano, de segunda a domingo. */
    public record SemanaDoPlano(int numero, LocalDate inicio, LocalDate fim, List<CorridaPrevista> corridas) {
    }

    /**
     * Uma corrida prevista. Com diaSemana, data é o dia dela nesta semana do plano (a tela não
     * precisa fazer a conta); sem dia, os dois vêm nulos. feita vem preenchida quando o aluno já
     * registrou essa corrida.
     */
    public record CorridaPrevista(Long id, DayOfWeek diaSemana, LocalDate data, TipoCorrida tipo,
                                  Integer duracaoMin, Double distanciaKm, Integer paceDeSeg, Integer paceAteSeg,
                                  String descricao, Feita feita) {
    }

    public record Feita(Long id, LocalDate data, double distanciaKm, int duracaoSeg, int paceSeg) {
    }
}
