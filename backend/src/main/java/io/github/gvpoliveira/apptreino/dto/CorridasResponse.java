package io.github.gvpoliveira.apptreino.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * Tudo que a página de corrida mostra: o plano ativo (ou null), o resumo por semana, os alertas
 * e as corridas feitas, da mais nova pra mais antiga. hoje é a data no fuso de São Paulo, pra a
 * tela saber quais corridas já podem receber a dor do dia seguinte.
 */
public record CorridasResponse(
        AlunoRef aluno,
        LocalDate hoje,
        PlanoCorridaResponse plano,
        List<ResumoDaSemana> semanas,
        List<Alerta> alertas,
        List<CorridaResponse> corridas) {

    /**
     * Uma semana do calendário (segunda a domingo), da mais antiga pra mais nova.
     * paceLeveSeg é o pace médio só das corridas leves: é o número que mostra o condicionamento
     * melhorando, porque o esforço delas é sempre o mesmo. variacaoPercentual compara os km com a
     * semana anterior (nula se a anterior não teve corrida). dorMaxima junta a dor durante e no dia seguinte.
     */
    public record ResumoDaSemana(LocalDate inicio, int corridas, double km, int duracaoSeg, Integer paceLeveSeg,
                                 Double maiorDistanciaKm, Integer variacaoPercentual, Integer dorMaxima) {
    }

    /** Um aviso pra tela. tipo: DOR_ALTA, DOR_DIA_SEGUINTE ou DOR_SUBINDO. corridaId aponta a corrida, quando é de uma só. */
    public record Alerta(String tipo, String mensagem, Long corridaId) {
    }
}
