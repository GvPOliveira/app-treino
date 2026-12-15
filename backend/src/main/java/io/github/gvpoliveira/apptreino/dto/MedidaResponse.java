package io.github.gvpoliveira.apptreino.dto;

import io.github.gvpoliveira.apptreino.model.MedidaCorporal;
import io.github.gvpoliveira.apptreino.model.Medidas;

import java.time.LocalDate;

/** Uma medição, como a tela mostra. O que não foi medido vem null. */
public record MedidaResponse(
        LocalDate data,
        Double pesoKg,
        Double gorduraPercentual,
        Double cinturaCm,
        Double abdomenCm,
        Double quadrilCm,
        Double peitoCm,
        Double bracoCm,
        Double coxaCm,
        Double panturrilhaCm) {

    public static MedidaResponse de(MedidaCorporal medida) {
        Medidas m = medida.getMedidas();
        return new MedidaResponse(medida.getData(), m.pesoKg(), m.gorduraPercentual(), m.cinturaCm(), m.abdomenCm(),
                m.quadrilCm(), m.peitoCm(), m.bracoCm(), m.coxaCm(), m.panturrilhaCm());
    }
}
