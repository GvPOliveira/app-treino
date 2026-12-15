package io.github.gvpoliveira.apptreino.dto;

import io.github.gvpoliveira.apptreino.dto.ResumoSessao.CardioFeito;
import io.github.gvpoliveira.apptreino.dto.ResumoSessao.Dor;
import io.github.gvpoliveira.apptreino.model.enums.TipoSerie;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** Um treino do histórico, completo: o que o aluno fez em cada série, ao lado do que estava previsto. */
public record SessaoDetalheResponse(
        Long id,
        LocalDate data,
        Instant registradaEm,
        String letra,
        String treino,
        String observacao,
        Dor dor,
        List<Exercicio> exercicios,
        List<CardioFeito> cardios) {

    /** As séries feitas de um exercício do catálogo, na ordem em que foram registradas. */
    public record Exercicio(String nome, boolean cargaPorHalter, List<Serie> series) {
    }

    /**
     * {@code id} é o da série feita (o que a correção manda de volta). Os campos "previsto" são a
     * cópia do que valia naquele dia: não mudam se a professora editar o treino depois.
     */
    public record Serie(Long id, int ordem, TipoSerie tipo, int previstoRepsMin, int previstoRepsMax,
                        Double previstoCarga, Integer previstoSobraAlvo, double carga, int reps, Integer sobra) {
    }
}
