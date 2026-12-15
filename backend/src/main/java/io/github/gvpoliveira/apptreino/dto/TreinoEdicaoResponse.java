package io.github.gvpoliveira.apptreino.dto;

import io.github.gvpoliveira.apptreino.model.enums.TipoDivisao;
import io.github.gvpoliveira.apptreino.model.enums.TipoSerie;

import java.time.DayOfWeek;
import java.util.List;

/** O treino pra professora editar: mesmo formato do {@link TreinoRequest}, com os dados do catálogo. */
public record TreinoEdicaoResponse(
        Long id,
        String letra,
        String nome,
        DayOfWeek diaSemana,
        RotinaRef rotina,
        List<Exercicio> exercicios,
        List<CardioDoTreino> cardios) {

    /** {@code diasOcupados}: dias que já têm outro treino (só nas rotinas por dia da semana). */
    public record RotinaRef(Long id, String nome, TipoDivisao tipoDivisao, AlunoRef aluno,
                            List<DayOfWeek> diasOcupados) {
    }

    /** {@code id}: o do exercício dentro do treino, que a edição devolve pra manter o mesmo. */
    public record Exercicio(Long id, ExercicioCatalogoResponse exercicio, Integer descansoSegundos, String observacao,
                            List<Serie> series) {
    }

    /** {@code id}: o da série, que a edição devolve pra manter a mesma. */
    public record Serie(Long id, TipoSerie tipo, int repsMin, int repsMax, Double carga, Integer sobraAlvo) {
    }
}
