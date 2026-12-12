package io.github.gvpoliveira.apptreino.service;

import io.github.gvpoliveira.apptreino.model.SerieFeita;
import io.github.gvpoliveira.apptreino.model.enums.TipoSerie;

import java.util.List;

/**
 * Se o aluno já pode subir a carga de um exercício, olhando a última vez que ele fez:
 * <ul>
 *   <li>só as séries de trabalho contam (aquecimento não);</li>
 *   <li>em todas elas o aluno fez o máximo da faixa de repetições ou mais;</li>
 *   <li>e com a carga prevista ou mais (se ele baixou o peso, ainda não é hora).</li>
 * </ul>
 * Só o aluno vê esse aviso, na tela do treino: quem decide subir a carga é ele.
 * Classe sem Spring e sem banco, pra testar com teste unitário puro.
 */
final class SugestaoDeCarga {

    private SugestaoDeCarga() {
    }

    /** {@code series}: as séries feitas de um exercício numa sessão. */
    static boolean podeSubir(List<SerieFeita> series) {
        List<SerieFeita> trabalho = series.stream()
                .filter(serie -> serie.getPrevistoTipo() == TipoSerie.TRABALHO)
                .toList();
        return !trabalho.isEmpty() && trabalho.stream().allMatch(SugestaoDeCarga::bateuOMaximo);
    }

    private static boolean bateuOMaximo(SerieFeita serie) {
        boolean repsNoMaximo = serie.getReps() >= serie.getPrevistoRepsMax();
        boolean cargaPrevistaOuMais = serie.getPrevistoCarga() == null || serie.getCarga() >= serie.getPrevistoCarga();
        return repsNoMaximo && cargaPrevistaOuMais;
    }
}
