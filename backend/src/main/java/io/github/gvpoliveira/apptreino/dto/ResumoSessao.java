package io.github.gvpoliveira.apptreino.dto;

import io.github.gvpoliveira.apptreino.model.Cardio;
import io.github.gvpoliveira.apptreino.model.Sessao;
import io.github.gvpoliveira.apptreino.model.enums.LocalDor;
import io.github.gvpoliveira.apptreino.model.enums.TipoCardio;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Um treino que o aluno registrou, do jeito que a professora acompanha:
 * o "como foi", a dor, o cardio e os exercícios em que ele mudou a carga.
 */
public record ResumoSessao(
        Long id,
        AlunoRef aluno,
        String letra,
        String treino,
        LocalDate data,
        Instant registradaEm,
        String observacao,
        Dor dor,
        List<CardioFeito> cardios,
        List<MudancaDeCarga> mudancasDeCarga) {

    /** Nulo quando o aluno não informou. Nível 0 é "sem dor". */
    public record Dor(int nivel, Set<LocalDor> locais, String outroLocal) {

        /**
         * Copia os locais. O que vem da entidade é a coleção do Hibernate, que só busca no banco
         * quando alguém lê; o JSON é escrito depois que a transação fechou, e aí ler daria
         * LazyInitializationException. A cópia lê agora, ainda dentro da transação.
         * O TreeSet deixa os locais na ordem do enum, sempre a mesma no JSON.
         */
        public Dor {
            locais = Collections.unmodifiableSortedSet(new TreeSet<>(locais));
        }

        /** A dor relatada no treino; nula quando o aluno não informou. */
        public static Dor da(Sessao sessao) {
            return sessao.getDorNivel() == null ? null
                    : new Dor(sessao.getDorNivel(), sessao.getDorLocais(), sessao.getDorOutroLocal());
        }
    }

    public record CardioFeito(TipoCardio tipo, int minutos, Double velocidadeKmh, Double inclinacao, Integer nivel,
                              Double distanciaKm) {

        public static CardioFeito de(Cardio cardio) {
            return new CardioFeito(cardio.getTipo(), cardio.getMinutos(), cardio.getVelocidadeKmh(),
                    cardio.getInclinacao(), cardio.getNivel(), cardio.getDistanciaKm());
        }
    }

    /**
     * O aluno usou uma carga diferente da prevista ({@code de}): a maior carga feita foi {@code para}.
     * {@code para} maior que {@code de}: subiu; menor: baixou.
     */
    public record MudancaDeCarga(String exercicio, boolean cargaPorHalter, double de, double para) {
    }
}
