package io.github.gvpoliveira.apptreino.dto;

import io.github.gvpoliveira.apptreino.model.enums.MomentoCardio;
import io.github.gvpoliveira.apptreino.model.enums.TipoCardio;
import io.github.gvpoliveira.apptreino.model.enums.TipoSerie;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.DayOfWeek;
import java.util.List;

/**
 * Criar ou editar um treino. Na edição, a lista de exercícios e a de séries de cada um passam
 * a ser exatamente as que vierem aqui. Exercício e série que já existem vêm com o {@code id}
 * (o de {@code GET /api/professor/treinos/{id}}) e são atualizados no lugar, mantendo o id;
 * sem id, entram como novos.
 */
public record TreinoRequest(
        @NotBlank(message = "Dê um nome pro treino.")
        @Size(max = 100, message = "O nome do treino pode ter no máximo 100 caracteres.")
        String nome,

        /* Só nas rotinas por dia da semana (o service confere). */
        DayOfWeek diaSemana,

        @NotEmpty(message = "Adicione pelo menos um exercício.")
        @Size(max = 30, message = "Um treino pode ter no máximo 30 exercícios.")
        List<@NotNull @Valid Exercicio> exercicios,

        /* Opcional: sem cardio, pode faltar. */
        @Size(max = 10, message = "Um treino pode ter no máximo 10 cardios.")
        List<@NotNull @Valid Cardio> cardios) {

    /** Repetições de uma série: até 100. Num exercício por tempo, a série é em segundos: até 600 (10 min). */
    public static final int MAX_REPS = 100;
    public static final int MAX_SEGUNDOS = 600;

    public TreinoRequest {
        cardios = cardios == null ? List.of() : cardios;
    }

    public record Exercicio(
            /* Id do exercício dentro do treino, na edição. Nulo: exercício novo. */
            Long id,

            @NotNull(message = "Escolha o exercício.")
            Long exercicioId,

            @PositiveOrZero(message = "O descanso não pode ser negativo.")
            @Max(value = 600, message = "O descanso pode ser de no máximo 600 segundos.")
            Integer descansoSegundos,

            @Size(max = 500, message = "A observação do exercício pode ter no máximo 500 caracteres.")
            String observacao,

            @NotEmpty(message = "Cada exercício precisa de pelo menos uma série.")
            @Size(max = 20, message = "Um exercício pode ter no máximo 20 séries.")
            List<@NotNull @Valid Serie> series) {
    }

    public record Serie(
            /* Id da série, na edição. Nulo: série nova. */
            Long id,

            @NotNull(message = "Informe o tipo de cada série.")
            TipoSerie tipo,

            /*
             * Repetições ou, num exercício por tempo, segundos. O limite aqui é o maior dos dois; o de
             * repetições (100) depende do exercício e fica no TreinoService.
             */
            @NotNull(message = "Informe as repetições de todas as séries.")
            @Min(value = 1, message = "As repetições vão de 1 a 100.")
            @Max(value = TreinoRequest.MAX_SEGUNDOS, message = "O tempo vai de 1 a 600 segundos.")
            Integer repsMin,

            @NotNull(message = "Informe as repetições de todas as séries.")
            @Min(value = 1, message = "As repetições vão de 1 a 100.")
            @Max(value = TreinoRequest.MAX_SEGUNDOS, message = "O tempo vai de 1 a 600 segundos.")
            Integer repsMax,

            @PositiveOrZero(message = "A carga não pode ser negativa.")
            @Max(value = 1000, message = "A carga pode ser de no máximo 1000 kg.")
            Double carga,

            @Min(value = 0, message = "A sobra vai de 0 a 10 repetições.")
            @Max(value = 10, message = "A sobra vai de 0 a 10 repetições.")
            Integer sobraAlvo) {

        // Os campos nulos já são barrados pelo @NotNull; aqui só a comparação
        @AssertTrue(message = "O mínimo de repetições não pode ser maior que o máximo.")
        public boolean isFaixaValida() {
            return repsMin == null || repsMax == null || repsMin <= repsMax;
        }
    }

    /**
     * Só o tempo é obrigatório. Os outros campos dependem do aparelho (a tela mostra
     * só os que fazem sentido pra cada tipo) e vão em branco quando não se aplicam.
     */
    public record Cardio(
            @NotNull(message = "Escolha se o cardio é antes ou depois da musculação.")
            MomentoCardio momento,

            @NotNull(message = "Escolha o tipo de cardio.")
            TipoCardio tipo,

            @NotNull(message = "No cardio, informe o tempo.")
            @Min(value = 1, message = "O tempo do cardio vai de 1 a 300 minutos.")
            @Max(value = 300, message = "O tempo do cardio vai de 1 a 300 minutos.")
            Integer minutos,

            @Positive(message = "A velocidade tem que ser maior que zero.")
            @Max(value = 30, message = "A velocidade pode ser de no máximo 30 km/h.")
            Double velocidadeKmh,

            @PositiveOrZero(message = "A inclinação não pode ser negativa.")
            @Max(value = 30, message = "A inclinação pode ser de no máximo 30%.")
            Double inclinacao,

            @Min(value = 1, message = "O nível vai de 1 a 50.")
            @Max(value = 50, message = "O nível vai de 1 a 50.")
            Integer nivel,

            @Positive(message = "A distância tem que ser maior que zero.")
            @Max(value = 100, message = "A distância pode ser de no máximo 100 km.")
            Double distanciaKm,

            @Size(max = 300, message = "A observação do cardio pode ter no máximo 300 caracteres.")
            String observacao) {
    }
}
