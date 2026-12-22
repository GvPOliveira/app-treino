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
     * @param dias           os dias com treino no período, do mais antigo pro mais novo (o calendário)
     */
    public record Frequencia(Integer metaSemanal, int treinos, double mediaPorSemana, List<SemanaDeTreino> semanas,
                             List<DiaDeTreino> dias) {
    }

    /** {@code inicio}: a segunda-feira da semana. */
    public record SemanaDeTreino(LocalDate inicio, int treinos) {
    }

    /** Um dia com treino: quase sempre um só, mas dá pra registrar dois no mesmo dia. */
    public record DiaDeTreino(LocalDate data, List<TreinoRef> treinos) {
    }

    /** O treino da rotina (A, B, C...) em que algo foi feito. {@code nome}: "Treino A: pernas". */
    public record TreinoRef(Long id, String letra, String nome) {
    }

    /**
     * Como o exercício está, olhando a melhor série de trabalho de cada treino (mais carga; empatou,
     * mais repetições). Na dupla progressão, a carga fica parada enquanto as repetições sobem: subir
     * repetições na mesma carga também é evoluir.
     */
    public enum Situacao {
        /** Feito uma vez só até hoje: ainda não tem com o que comparar. */
        NOVO,
        /** A melhor série passou da anterior em algum treino do período. */
        EVOLUINDO,
        /** Sem passar da melhor série no período, mas há poucos treinos (menos que o de "sem progresso"). */
        MANTENDO,
        /** Vários treinos seguidos sem passar da melhor série (ver {@code treinosSemPassar}). */
        SEM_PROGRESSO
    }

    /**
     * Um exercício feito no período, com a melhor série de trabalho de cada treino.
     *
     * @param porTempo         exercício medido em tempo (prancha): as "repetições" daqui são segundos
     * @param semCarga         exercício sem peso (ex.: prancha, abdominal): aí a evolução é em repetições
     * @param treino           o treino da rotina em que foi feito por último (a tela agrupa por ele)
     * @param repsMin          a faixa de repetições prevista na última vez (a tela desenha o mínimo e o máximo)
     * @param situacao         ver {@link Situacao}
     * @param treinosSemPassar treinos seguidos na melhor série até hoje, contando o que chegou nela (1 = o último
     *                         treino foi o recorde)
     * @param pontos           um por treino no período, do mais antigo pro mais novo
     * @param recorde          a melhor série de trabalho de todos os tempos (não só do período)
     * @param variacao         carga do último treino menos a do primeiro, no período (repetições, se sem carga);
     *                         null com um treino só
     */
    public record EvolucaoExercicio(Long id, String nome, boolean cargaPorHalter, boolean porTempo, boolean semCarga,
                                    TreinoRef treino,
                                    int repsMin, int repsMax, Situacao situacao, int treinosSemPassar,
                                    List<Ponto> pontos, Recorde recorde, Double variacao) {
    }

    /** O treino de um dia: a melhor série ({@code carga} × {@code reps}) e todas as séries de trabalho. */
    public record Ponto(LocalDate data, double carga, int reps, List<SerieDoDia> series) {
    }

    /** {@code sobra}: quantas repetições ainda dava pra fazer; null quando o aluno não informou. */
    public record SerieDoDia(double carga, int reps, Integer sobra) {
    }

    public record Recorde(LocalDate data, double carga, int reps) {
    }

    /** O que vale olhar com atenção no período. */
    public record Atencao(List<Estagnado> estagnados, List<AbaixoDaFaixa> abaixoDaFaixa,
                          List<QuedaDeVolume> quedasDeVolume, List<DorRelatada> dores) {
    }

    /**
     * Exercício em que o último treino rendeu menos que o anterior, com o mesmo número de séries e sem
     * melhorar a melhor série. A situação olha só a melhor série, então não mostra isso.
     *
     * @param antes      data do penúltimo treino do período com esse exercício; {@code depois}, a do último
     * @param repsAntes  soma das repetições (segundos, se por tempo) das séries de trabalho
     * @param percentual quanto o volume caiu (carga × repetições; só repetições, se sem carga). Ex.: 10
     */
    public record QuedaDeVolume(Long exercicioId, String exercicio, boolean porTempo, LocalDate antes,
                                LocalDate depois, int repsAntes, int repsDepois, int percentual) {
    }

    /**
     * Exercício que está há {@code treinos} treinos seguidos sem passar da melhor série,
     * {@code carga} × {@code reps} (só as repetições, se sem carga). {@code exercicioId} leva à evolução dele.
     */
    public record Estagnado(Long exercicioId, String exercicio, boolean cargaPorHalter, boolean porTempo,
                            boolean semCarga, int treinos, double carga, int reps) {
    }

    /**
     * Exercício em que o aluno costuma fazer menos repetições do que o mínimo previsto.
     *
     * @param exercicioId leva à evolução do exercício
     * @param vezes     treinos do período em que ficou abaixo
     * @param treinos   treinos do período com esse exercício
     * @param mediaReps média de repetições das séries de trabalho no período
     */
    public record AbaixoDaFaixa(Long exercicioId, String exercicio, boolean porTempo, int vezes, int treinos,
                                double mediaReps, int repsMin, int repsMax) {
    }

    public record DorRelatada(LocalDate data, String treinoLetra, String treinoNome, int nivel,
                              Set<LocalDor> locais, String outroLocal) {
    }

    /** {@code vezes}: quantos cardios foram feitos (pode ter mais de um no mesmo treino). */
    public record CardioResumo(int vezes, int minutos, List<CardioPorTipo> porTipo) {
    }

    /** {@code km}: soma do que dá pra saber (distância, ou velocidade × tempo); null se nenhum informou. */
    public record CardioPorTipo(TipoCardio tipo, int vezes, int minutos, Double km) {
    }
}
