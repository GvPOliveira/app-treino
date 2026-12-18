package io.github.gvpoliveira.apptreino.dto;

import io.github.gvpoliveira.apptreino.dto.ResumoSessao.CardioFeito;
import io.github.gvpoliveira.apptreino.dto.ResumoSessao.Dor;
import io.github.gvpoliveira.apptreino.model.enums.TipoSerie;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Um treino do histórico, completo: o que o aluno fez em cada série, ao lado do que estava previsto,
 * e o que ficou sem marcar (pra completar o treino depois).
 */
public record SessaoDetalheResponse(
        Long id,
        LocalDate data,
        Instant registradaEm,
        String letra,
        String treino,
        String observacao,
        Dor dor,
        List<Exercicio> exercicios,
        List<CardioFeito> cardios,
        List<CardioDoTreino> cardiosPrevistos) {

    /**
     * As séries feitas de um exercício do catálogo e as que ficaram sem marcar. Os exercícios vêm na
     * ordem em que foram registrados; os que o aluno pulou inteiros vêm no fim, com {@code series} vazia.
     */
    public record Exercicio(String nome, boolean cargaPorHalter, boolean porTempo, List<Serie> series,
                            List<SerieNaoFeita> naoFeitas) {
    }

    /**
     * Uma série do treino que não está nesta sessão. A correção manda o {@code seriePrevistaId} em
     * "novas" pra acrescentar. O previsto é o de agora (não houve cópia no dia: ela não foi feita).
     */
    public record SerieNaoFeita(Long seriePrevistaId, int ordem, TipoSerie tipo, int previstoRepsMin,
                                int previstoRepsMax, Double previstoCarga, Integer previstoSobraAlvo) {
    }

    /**
     * {@code id} é o da série feita (o que a correção manda de volta). Os campos "previsto" são a
     * cópia do que valia naquele dia: não mudam se a professora editar o treino depois.
     */
    public record Serie(Long id, int ordem, TipoSerie tipo, int previstoRepsMin, int previstoRepsMax,
                        Double previstoCarga, Integer previstoSobraAlvo, double carga, int reps, Integer sobra) {
    }
}
