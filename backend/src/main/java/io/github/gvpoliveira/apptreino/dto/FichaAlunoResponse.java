package io.github.gvpoliveira.apptreino.dto;

import io.github.gvpoliveira.apptreino.model.enums.Dificuldade;
import io.github.gvpoliveira.apptreino.model.enums.Objetivo;
import io.github.gvpoliveira.apptreino.model.enums.TipoDivisao;

import java.util.List;

/**
 * Ficha do aluno que a professora vê. Sem rotina ativa, {@code rotina} e {@code semana}
 * são nulos; sem nenhum treino registrado, {@code ultimoTreino} é nulo.
 */
public record FichaAlunoResponse(
        Long id,
        String nome,
        String anotacoes,
        RotinaAtual rotina,
        Semana semana,
        ResumoSessao ultimoTreino) {

    /** {@code proximoTreino} é nulo enquanto a rotina não tem treinos. */
    public record RotinaAtual(Long id, String nome, Objetivo objetivo, Dificuldade dificuldade,
                              TipoDivisao tipoDivisao, int metaSemanal, List<String> letras,
                              TreinoRef proximoTreino) {
    }

    public record TreinoRef(String letra, String nome) {
    }
}
