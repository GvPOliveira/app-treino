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
     * Primeiro dia do período. Nunca antes do primeiro treino: quem começou há 5 dias e olha
     * "3 meses" teria 12 semanas vazias puxando a média por semana pra baixo. Sem nenhum treino,
     * 4 semanas e 3 meses ficam inteiros, e TUDO é só hoje.
     */
    public LocalDate inicio(LocalDate hoje, LocalDate primeiroTreino) {
        LocalDate padrao = switch (this) {
            case SEMANAS_4 -> hoje.minusWeeks(4).plusDays(1);
            case MESES_3 -> hoje.minusMonths(3).plusDays(1);
            case TUDO -> hoje;
        };
        if (primeiroTreino == null || primeiroTreino.isAfter(hoje)) {
            return padrao;
        }
        return this == TUDO || primeiroTreino.isAfter(padrao) ? primeiroTreino : padrao;
    }
}
