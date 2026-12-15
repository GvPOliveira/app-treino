package io.github.gvpoliveira.apptreino.dto;

import io.github.gvpoliveira.apptreino.model.enums.LocalDor;
import io.github.gvpoliveira.apptreino.model.enums.TipoCardio;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Corpo de POST /api/aluno/sessoes.
 * <p>
 * As anotações (Bean Validation) conferem o formato: campos obrigatórios, limites e tamanhos.
 * O que depende do banco (o treino é do aluno? a série é desse treino?) fica no SessaoService.
 */
public record NovaSessaoRequest(
        @NotNull(message = "Informe o treino.")
        Long treinoId,

        List<@NotNull @Valid SerieFeita> series,

        List<@NotNull @Valid Cardio> cardios,

        @Size(max = 1000, message = "A observação pode ter no máximo 1000 caracteres.")
        String observacao,

        @Valid
        Dor dor,

        // Os dois abaixo são opcionais. Vêm do celular quando o treino foi feito sem internet:
        // a data em que foi feito e um identificador único, pra não gravar o mesmo treino duas vezes.
        LocalDate data,

        UUID idCliente) {

    // Construtor compacto do record: troca listas ausentes (null) por listas vazias
    public NovaSessaoRequest {
        series = series == null ? List.of() : series;
        cardios = cardios == null ? List.of() : cardios;
    }

    @AssertTrue(message = "Registre pelo menos uma série ou um cardio.")
    public boolean isSerieOuCardioInformado() {
        return !series.isEmpty() || !cardios.isEmpty();
    }

    public record SerieFeita(
            @NotNull(message = "Informe a série prevista.")
            Long seriePrevistaId,

            @NotNull(message = "Informe a carga de todas as séries feitas.")
            @PositiveOrZero(message = "A carga não pode ser negativa.")
            @Max(value = 1000, message = "A carga pode ser de no máximo 1000 kg.")
            Double carga,

            @NotNull(message = "Informe as repetições de todas as séries feitas.")
            @PositiveOrZero(message = "As repetições não podem ser negativas.")
            Integer reps,

            @PositiveOrZero(message = "As repetições que sobraram não podem ser negativas.")
            Integer sobra) {
    }

    public record Cardio(
            @NotNull(message = "Informe o tipo de cardio.")
            TipoCardio tipo,

            @NotNull(message = "No cardio, informe o tempo.")
            @Positive(message = "No cardio, o tempo tem que ser maior que zero.")
            Integer minutos,

            @Positive(message = "No cardio, a velocidade tem que ser maior que zero.")
            Double velocidadeKmh,

            @PositiveOrZero(message = "No cardio, a inclinação não pode ser negativa.")
            Double inclinacao,

            @Positive(message = "No cardio, o nível tem que ser maior que zero.")
            Integer nivel,

            @Positive(message = "No cardio, a distância tem que ser maior que zero.")
            Double distanciaKm) {
    }

    public record Dor(
            @NotNull(message = "Informe o nível de dor.")
            @Min(value = 0, message = "O nível de dor vai de 0 a 10.")
            @Max(value = 10, message = "O nível de dor vai de 0 a 10.")
            Integer nivel,

            List<@NotNull LocalDor> locais,

            @Size(max = 60, message = "O outro local de dor pode ter no máximo 60 caracteres.")
            String outroLocal) {

        public Dor {
            locais = locais == null ? List.of() : locais;
        }
    }
}
