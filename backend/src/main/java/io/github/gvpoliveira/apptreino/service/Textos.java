package io.github.gvpoliveira.apptreino.service;

/** Ajustes de texto que chegam da tela. */
final class Textos {

    private Textos() {
    }

    /** Texto em branco vira nulo; o resto perde os espaços das pontas. */
    static String ouNulo(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }
}
