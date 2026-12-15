package io.github.gvpoliveira.apptreino.model;

import jakarta.persistence.Embeddable;

/**
 * Os valores de uma medição: peso (kg), gordura (%) e circunferências (cm). Qualquer um pode
 * faltar (null): o aluno preenche só o que mediu.
 * <p>
 * É um record, então não muda depois de criado: corrigir uma medição é trocar o objeto inteiro
 * (ver MedidaCorporal.registrar), que é exatamente o que o PUT faz. O @Embeddable diz ao
 * Hibernate que os campos ficam em colunas da própria tabela medida_corporal (peso_kg,
 * cintura_cm...), sem uma tabela só pra eles.
 */
@Embeddable
public record Medidas(
        Double pesoKg,
        Double gorduraPercentual,
        Double cinturaCm,
        Double abdomenCm,
        Double quadrilCm,
        Double peitoCm,
        Double bracoCm,
        Double coxaCm,
        Double panturrilhaCm) {
}
