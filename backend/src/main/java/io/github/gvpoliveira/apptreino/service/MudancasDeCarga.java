package io.github.gvpoliveira.apptreino.service;

import io.github.gvpoliveira.apptreino.dto.ResumoSessao.MudancaDeCarga;
import io.github.gvpoliveira.apptreino.model.Exercicio;
import io.github.gvpoliveira.apptreino.model.SerieFeita;
import io.github.gvpoliveira.apptreino.model.enums.TipoSerie;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Exercícios em que o aluno usou uma carga diferente da que estava prevista, num treino: mais
 * (subiu) ou menos (baixou). A professora vê isso no resumo do treino, porque a carga prevista
 * acompanha a do último treino (ver SeriePrevista.acompanharCarga).
 * <p>
 * Compara a maior carga prevista com a maior feita, nas séries de trabalho com carga. Usa a cópia
 * do previsto que cada série feita guarda: o "de" é o que estava previsto naquele dia.
 * Classe sem Spring e sem banco, pra testar com teste unitário puro.
 */
final class MudancasDeCarga {

    private MudancasDeCarga() {
    }

    static List<MudancaDeCarga> doTreino(List<SerieFeita> series) {
        // LinkedHashMap mantém a ordem em que os exercícios foram feitos
        Map<Exercicio, List<SerieFeita>> trabalhoPorExercicio = new LinkedHashMap<>();
        for (SerieFeita serie : series) {
            if (serie.getPrevistoTipo() == TipoSerie.TRABALHO && serie.getPrevistoCarga() != null) {
                trabalhoPorExercicio.computeIfAbsent(serie.getExercicio(), e -> new ArrayList<>()).add(serie);
            }
        }

        List<MudancaDeCarga> mudancas = new ArrayList<>();
        trabalhoPorExercicio.forEach((exercicio, trabalho) -> {
            double prevista = trabalho.stream().mapToDouble(SerieFeita::getPrevistoCarga).max().orElseThrow();
            double feita = trabalho.stream().mapToDouble(SerieFeita::getCarga).max().orElseThrow();
            if (feita != prevista) {
                mudancas.add(new MudancaDeCarga(exercicio.getNome(), exercicio.isCargaPorHalter(), prevista, feita));
            }
        });
        return mudancas;
    }
}
