package io.github.gvpoliveira.apptreino.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Uma página do histórico de treinos do aluno, do mais novo pro mais antigo.
 *
 * @param temMais se existe uma próxima página (a tela mostra "Ver mais")
 */
public record HistoricoResponse(List<Item> sessoes, int pagina, boolean temMais) {

    /**
     * Um treino feito, resumido pra lista.
     *
     * @param minutosDeCardio soma do tempo de todos os cardios (0 sem cardio)
     * @param dor             nível de dor relatado (0 a 10); nulo quando não informou
     */
    public record Item(Long id, LocalDate data, String letra, String treino, int exercicios, int series,
                       int minutosDeCardio, Integer dor) {
    }
}
