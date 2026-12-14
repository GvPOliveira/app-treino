package io.github.gvpoliveira.apptreino.dto;

import io.github.gvpoliveira.apptreino.model.enums.LocalDor;
import io.github.gvpoliveira.apptreino.model.enums.TipoCardio;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 * Estatísticas de um aluno num período: o que a tela de evolução e o PDF mostram.
 * A mesma resposta serve pro aluno e pra professora dele.
 */
public record EstatisticasResponse(
        AlunoRef aluno,
        Periodo periodo,
        LocalDate inicio,
        LocalDate fim,
        Frequencia frequencia,
        List<EvolucaoExercicio> exercicios,
        Atencao atencao,
        CardioResumo cardio) {

    /**
     * @param metaSemanal    treinos por semana da rotina ativa (null sem rotina)
     * @param mediaPorSemana treinos ÷ semanas do período (o período pode ter semana incompleta)
     * @param semanas        cada semana do período (de segunda a domingo), da mais antiga pra mais nova
     */
    public record Frequencia(Integer metaSemanal, int treinos, double mediaPorSemana, List<SemanaDeTreino> semanas) {
    }

    /** {@code inicio}: a segunda-feira da semana. */
    public record SemanaDeTreino(LocalDate inicio, int treinos) {
    }

    /**
     * Um exercício feito no período, com a melhor série de trabalho de cada treino.
     *
     * @param semCarga  exercício sem peso (ex.: prancha, abdominal): aí a evolução é em repetições
     * @param pontos    um por treino no período, do mais antigo pro mais novo
     * @param recorde   a melhor série de trabalho de todos os tempos (não só do período)
     * @param variacao  carga do último treino menos a do primeiro, no período (repetições, se sem carga);
     *                  null com um treino só
     */
    public record EvolucaoExercicio(Long id, String nome, boolean cargaPorHalter, boolean semCarga,
                                    List<Ponto> pontos, Recorde recorde, Double variacao) {
    }

    /** O treino de um dia: a melhor série ({@code carga} × {@code reps}) e todas as séries de trabalho. */
    public record Ponto(LocalDate data, double carga, int reps, List<SerieDoDia> series) {
    }

    public record SerieDoDia(double carga, int reps) {
    }

    public record Recorde(LocalDate data, double carga, int reps) {
    }

    /** O que vale olhar com atenção no período. */
    public record Atencao(List<Estagnado> estagnados, List<AbaixoDaFaixa> abaixoDaFaixa, List<DorRelatada> dores) {
    }

    /** Exercício que está há {@code treinos} treinos seguidos sem passar de {@code carga}. */
    public record Estagnado(String exercicio, boolean cargaPorHalter, int treinos, double carga) {
    }

    /**
     * Exercício em que o aluno costuma fazer menos repetições do que o mínimo previsto.
     *
     * @param vezes     treinos do período em que ficou abaixo
     * @param treinos   treinos do período com esse exercício
     * @param mediaReps média de repetições das séries de trabalho no período
     */
    public record AbaixoDaFaixa(String exercicio, int vezes, int treinos, double mediaReps, int repsMin, int repsMax) {
    }

    public record DorRelatada(LocalDate data, String treinoLetra, String treinoNome, int nivel,
                              Set<LocalDor> locais, String outroLocal) {
    }

    /** {@code vezes}: quantos cardios foram feitos (pode ter mais de um no mesmo treino). */
    public record CardioResumo(int vezes, int minutos, List<CardioPorTipo> porTipo) {
    }

    public record CardioPorTipo(TipoCardio tipo, int vezes, int minutos) {
    }
}
