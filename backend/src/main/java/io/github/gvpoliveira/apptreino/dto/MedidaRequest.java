package io.github.gvpoliveira.apptreino.dto;

import io.github.gvpoliveira.apptreino.model.Medidas;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;

import java.util.stream.Stream;

/**
 * Corpo de PUT /api/aluno/medidas/{data}. Tudo opcional, mas pelo menos um valor.
 * <p>
 * As faixas existem pra pegar erro de digitação (78 virou 780), não pra julgar o corpo de
 * ninguém: são largas de propósito.
 */
public record MedidaRequest(
        @DecimalMin(value = "20", message = "O peso vai de 20 a 400 kg.")
        @DecimalMax(value = "400", message = "O peso vai de 20 a 400 kg.")
        Double pesoKg,

        @DecimalMin(value = "1", message = "A gordura vai de 1% a 75%.")
        @DecimalMax(value = "75", message = "A gordura vai de 1% a 75%.")
        Double gorduraPercentual,

        @DecimalMin(value = "10", message = "As medidas vão de 10 a 250 cm.")
        @DecimalMax(value = "250", message = "As medidas vão de 10 a 250 cm.")
        Double cinturaCm,

        @DecimalMin(value = "10", message = "As medidas vão de 10 a 250 cm.")
        @DecimalMax(value = "250", message = "As medidas vão de 10 a 250 cm.")
        Double abdomenCm,

        @DecimalMin(value = "10", message = "As medidas vão de 10 a 250 cm.")
        @DecimalMax(value = "250", message = "As medidas vão de 10 a 250 cm.")
        Double quadrilCm,

        @DecimalMin(value = "10", message = "As medidas vão de 10 a 250 cm.")
        @DecimalMax(value = "250", message = "As medidas vão de 10 a 250 cm.")
        Double peitoCm,

        @DecimalMin(value = "10", message = "As medidas vão de 10 a 250 cm.")
        @DecimalMax(value = "250", message = "As medidas vão de 10 a 250 cm.")
        Double bracoCm,

        @DecimalMin(value = "10", message = "As medidas vão de 10 a 250 cm.")
        @DecimalMax(value = "250", message = "As medidas vão de 10 a 250 cm.")
        Double coxaCm,

        @DecimalMin(value = "10", message = "As medidas vão de 10 a 250 cm.")
        @DecimalMax(value = "250", message = "As medidas vão de 10 a 250 cm.")
        Double panturrilhaCm) {

    @AssertTrue(message = "Preencha pelo menos uma medida.")
    public boolean isAlgumValorInformado() {
        return Stream.of(pesoKg, gorduraPercentual, cinturaCm, abdomenCm, quadrilCm, peitoCm, bracoCm, coxaCm,
                panturrilhaCm).anyMatch(valor -> valor != null);
    }

    public Medidas medidas() {
        return new Medidas(pesoKg, gorduraPercentual, cinturaCm, abdomenCm, quadrilCm, peitoCm, bracoCm, coxaCm,
                panturrilhaCm);
    }
}
