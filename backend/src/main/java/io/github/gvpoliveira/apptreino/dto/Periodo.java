package io.github.gvpoliveira.apptreino.dto;

import java.time.LocalDate;

/** O período das estatísticas, contado até hoje (inclusive). */
public enum Periodo {

    SEMANAS_4("Últimas 4 semanas"),
    MESES_3("Últimos 3 meses"),
    /** Desde o primeiro treino registrado. */
    TUDO("Desde o primeiro treino");

    private final String descricao;

    Periodo(String descricao) {
        this.descricao = descricao;
    }

    public String getDescricao() {
        return descricao;
    }

    /**
     * Primeiro dia do período.
     * {@code primeiroTreino} só é usado em TUDO; sem nenhum treino, o período é só hoje.
     */
    public LocalDate inicio(LocalDate hoje, LocalDate primeiroTreino) {
        return switch (this) {
            case SEMANAS_4 -> hoje.minusWeeks(4).plusDays(1);
            case MESES_3 -> hoje.minusMonths(3).plusDays(1);
            case TUDO -> primeiroTreino == null || primeiroTreino.isAfter(hoje) ? hoje : primeiroTreino;
        };
    }
}
