package io.github.gvpoliveira.apptreino.service;

import io.github.gvpoliveira.apptreino.dto.ResumoSessao.SubirCarga;
import io.github.gvpoliveira.apptreino.model.Exercicio;
import io.github.gvpoliveira.apptreino.model.SerieFeita;
import io.github.gvpoliveira.apptreino.model.enums.TipoSerie;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Quando a professora pode subir a carga de um exercício. É a mesma regra que o aluno
 * vê na tela de treino ("Hora de subir a carga"), calculada sobre o que ele registrou:
 * <ul>
 *   <li>só as séries de trabalho contam (aquecimento não);</li>
 *   <li>em todas elas o aluno fez o máximo da faixa de repetições ou mais;</li>
 *   <li>e com a carga prevista ou mais (se ele baixou o peso, ainda não é hora).</li>
 * </ul>
 * Classe sem Spring e sem banco, pra testar com teste unitário puro.
 */
final class SugestaoDeCarga {

    private SugestaoDeCarga() {
    }

    static List<SubirCarga> prontosPraSubir(List<SerieFeita> series) {
        // LinkedHashMap mantém a ordem em que os exercícios foram feitos
        Map<Exercicio, List<SerieFeita>> trabalhoPorExercicio = new LinkedHashMap<>();
        for (SerieFeita serie : series) {
            if (serie.getPrevistoTipo() == TipoSerie.TRABALHO) {
                trabalhoPorExercicio.computeIfAbsent(serie.getExercicio(), e -> new ArrayList<>()).add(serie);
            }
        }

        List<SubirCarga> prontos = new ArrayList<>();
        trabalhoPorExercicio.forEach((exercicio, trabalho) -> {
            if (trabalho.stream().allMatch(SugestaoDeCarga::bateuOMaximo)) {
                double carga = trabalho.stream().mapToDouble(SerieFeita::getCarga).min().orElseThrow();
                int reps = trabalho.stream().mapToInt(SerieFeita::getPrevistoRepsMax).max().orElseThrow();
                prontos.add(new SubirCarga(exercicio.getNome(), carga, reps));
            }
        });
        return prontos;
    }

    private static boolean bateuOMaximo(SerieFeita serie) {
        boolean repsNoMaximo = serie.getReps() >= serie.getPrevistoRepsMax();
        boolean cargaPrevistaOuMais = serie.getPrevistoCarga() == null || serie.getCarga() >= serie.getPrevistoCarga();
        return repsNoMaximo && cargaPrevistaOuMais;
    }
}
