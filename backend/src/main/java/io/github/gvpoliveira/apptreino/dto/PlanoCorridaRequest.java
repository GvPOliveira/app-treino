package io.github.gvpoliveira.apptreino.dto;

import io.github.gvpoliveira.apptreino.model.enums.TipoCorrida;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

/**
 * Corpo de PUT /api/professor/alunos/{id}/plano-corrida: o plano inteiro, semana por semana.
 * A posição na lista é o número da semana (a primeira é a semana 1). Uma corrida com id é uma
 * que já existia; sem id, é nova. diaSemana (MONDAY a SUNDAY) é opcional; dentro da semana, as
 * corridas são gravadas na ordem dos dias, e as sem dia vão pro fim.
 */
public record PlanoCorridaRequest(
        @NotBlank(message = "Dê um nome ao plano.")
        @Size(max = 100, message = "O nome pode ter no máximo 100 caracteres.")
        String nome,

        @Size(max = 500, message = "O objetivo pode ter no máximo 500 caracteres.")
        String objetivo,

        @NotNull(message = "Informe a data de início.")
        LocalDate dataInicio,

        @NotNull(message = "Coloque pelo menos uma semana no plano.")
        @Size(min = 1, max = 52, message = "O plano tem de 1 a 52 semanas.")
        List<@NotNull @Valid Semana> semanas) {

    @AssertTrue(message = "Coloque pelo menos uma corrida no plano.")
    public boolean isAlgumaCorrida() {
        return semanas == null || semanas.stream().anyMatch(s -> !s.corridas().isEmpty());
    }

    public record Semana(
            @Size(max = 7, message = "Cada semana pode ter até 7 corridas.")
            List<@NotNull @Valid Corrida> corridas) {

        public Semana {
            corridas = corridas == null ? List.of() : corridas;
        }
    }

    public record Corrida(
            Long id,

            DayOfWeek diaSemana,

            @NotNull(message = "Escolha o tipo de cada corrida.")
            TipoCorrida tipo,

            @Min(value = 1, message = "O tempo de cada corrida vai de 1 a 600 minutos.")
            @Max(value = 600, message = "O tempo de cada corrida vai de 1 a 600 minutos.")
            Integer duracaoMin,

            @DecimalMin(value = "0.1", message = "A distância de cada corrida vai de 0,1 a 100 km.")
            @DecimalMax(value = "100", message = "A distância de cada corrida vai de 0,1 a 100 km.")
            Double distanciaKm,

            @Min(value = CorridaRequest.PACE_MAIS_RAPIDO, message = "O pace vai de 2:30 a 20:00 por km.")
            @Max(value = CorridaRequest.PACE_MAIS_LENTO, message = "O pace vai de 2:30 a 20:00 por km.")
            Integer paceDeSeg,

            @Min(value = CorridaRequest.PACE_MAIS_RAPIDO, message = "O pace vai de 2:30 a 20:00 por km.")
            @Max(value = CorridaRequest.PACE_MAIS_LENTO, message = "O pace vai de 2:30 a 20:00 por km.")
            Integer paceAteSeg,

            @Size(max = 500, message = "A descrição pode ter no máximo 500 caracteres.")
            String descricao) {

        @AssertTrue(message = "Em cada corrida, informe o tempo, a distância ou uma descrição.")
        public boolean isAlgoInformado() {
            return duracaoMin != null || distanciaKm != null || (descricao != null && !descricao.isBlank());
        }

        @AssertTrue(message = "No pace, o primeiro valor é o mais rápido (o menor), ex.: de 6:00 a 6:30.")
        public boolean isPaceEmOrdem() {
            return paceDeSeg == null || paceAteSeg == null || paceDeSeg <= paceAteSeg;
        }
    }
}
