package io.github.gvpoliveira.apptreino.dto;

import io.github.gvpoliveira.apptreino.model.Corrida;
import io.github.gvpoliveira.apptreino.model.CorridaPrevista;
import io.github.gvpoliveira.apptreino.model.enums.LocalCorrida;
import io.github.gvpoliveira.apptreino.model.enums.LocalDor;
import io.github.gvpoliveira.apptreino.model.enums.TipoCorrida;

import java.time.LocalDate;
import java.util.List;

/**
 * Uma corrida feita, como a tela mostra. paceSeg é segundos por km (5:30/km = 330).
 * prevista traz o que o plano pedia, pra comparar com o que foi feito; é nula numa corrida avulsa.
 */
public record CorridaResponse(
        Long id,
        LocalDate data,
        TipoCorrida tipo,
        LocalCorrida local,
        double distanciaKm,
        int duracaoSeg,
        int paceSeg,
        Integer esforco,
        Integer dorNivel,
        List<LocalDor> dorLocais,
        String dorOutroLocal,
        Integer dorDiaSeguinte,
        String observacao,
        Prevista prevista) {

    public record Prevista(Long id, int semana, TipoCorrida tipo, Integer duracaoMin, Double distanciaKm,
                           Integer paceDeSeg, Integer paceAteSeg, String descricao) {

        static Prevista de(CorridaPrevista p) {
            return p == null ? null : new Prevista(p.getId(), p.getSemana(), p.getTipo(), p.getDuracaoMin(),
                    p.getDistanciaKm(), p.getPaceDeSeg(), p.getPaceAteSeg(), p.getDescricao());
        }
    }

    public static CorridaResponse de(Corrida c) {
        return new CorridaResponse(c.getId(), c.getData(), c.getTipo(), c.getLocal(), c.getDistanciaKm(),
                c.getDuracaoSeg(), c.paceSeg(), c.getEsforco(), c.getDorNivel(),
                c.getDorLocais().stream().sorted().toList(), c.getDorOutroLocal(), c.getDorDiaSeguinte(),
                c.getObservacao(), Prevista.de(c.getPrevista()));
    }
}
