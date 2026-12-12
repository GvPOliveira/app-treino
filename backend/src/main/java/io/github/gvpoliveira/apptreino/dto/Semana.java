package io.github.gvpoliveira.apptreino.dto;

import io.github.gvpoliveira.apptreino.model.enums.StatusDia;

import java.time.LocalDate;
import java.util.List;

/** A semana do aluno, de segunda a domingo: usada no início do aluno e na ficha que a professora vê. */
public record Semana(int meta, int feitos, List<Dia> dias) {

    public record Dia(LocalDate data, StatusDia status) {
    }
}
