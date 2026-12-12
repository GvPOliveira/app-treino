package io.github.gvpoliveira.apptreino.model.enums;

/** Como os treinos da rotina se distribuem na semana. */
public enum TipoDivisao {
    /** Cada treino tem um dia fixo (ex.: A na segunda, B na quarta). */
    DIA_DA_SEMANA,
    /** Os treinos seguem em ordem (A, B, C, A...), em qualquer dia. */
    SEQUENCIA
}
