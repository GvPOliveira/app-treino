package io.github.gvpoliveira.apptreino.service;

import io.github.gvpoliveira.apptreino.dto.ResumoSessao.Progressao;
import io.github.gvpoliveira.apptreino.model.Exercicio;
import io.github.gvpoliveira.apptreino.model.SerieFeita;
import io.github.gvpoliveira.apptreino.model.enums.TipoSerie;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Exercícios em que o aluno usou mais carga do que a professora tinha estipulado, num treino.
 * Usa a cópia do previsto que cada série feita guarda: assim o "de" é o que estava estipulado
 * naquele dia, mesmo depois de o estipulado ter subido.
 * Classe sem Spring e sem banco, pra testar com teste unitário puro.
 */
final class ProgressaoDeCarga {

    private ProgressaoDeCarga() {
    }

    static List<Progressao> doTreino(List<SerieFeita> series) {
        // LinkedHashMap mantém a ordem em que os exercícios foram feitos
        Map<Exercicio, List<SerieFeita>> trabalhoPorExercicio = new LinkedHashMap<>();
        for (SerieFeita serie : series) {
            if (serie.getPrevistoTipo() == TipoSerie.TRABALHO && serie.getPrevistoCarga() != null) {
                trabalhoPorExercicio.computeIfAbsent(serie.getExercicio(), e -> new ArrayList<>()).add(serie);
            }
        }

        List<Progressao> progressoes = new ArrayList<>();
        trabalhoPorExercicio.forEach((exercicio, trabalho) -> {
            double estipulado = trabalho.stream().mapToDouble(SerieFeita::getPrevistoCarga).max().orElseThrow();
            double feita = trabalho.stream().mapToDouble(SerieFeita::getCarga).max().orElseThrow();
            if (feita > estipulado) {
                progressoes.add(new Progressao(exercicio.getNome(), exercicio.isCargaPorHalter(), estipulado, feita));
            }
        });
        return progressoes;
    }
}
