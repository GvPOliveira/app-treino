package io.github.gvpoliveira.apptreino.model.enums;

/**
 * O tipo de uma corrida, prevista ou feita. Segue os nomes que as assessorias de corrida usam.
 * O nome que aparece na tela fica no front.
 */
public enum TipoCorrida {
    /** Rodagem leve, num ritmo em que dá pra conversar. É a maior parte do volume. */
    LEVE,
    /** A corrida mais longa da semana, também em ritmo leve. */
    LONGO,
    /** Trecho contínuo em ritmo forte, mas controlado. */
    RITMO,
    /** Tiros: trechos fortes com recuperação entre eles. */
    INTERVALADO,
    /** Prova ou teste de distância (ex.: 5 km ou 10 km no máximo). */
    PROVA
}
