package io.github.gvpoliveira.apptreino.service;

import io.github.gvpoliveira.apptreino.dto.CorridasResponse.Alerta;
import io.github.gvpoliveira.apptreino.dto.CorridasResponse.ResumoDaSemana;
import io.github.gvpoliveira.apptreino.model.Corrida;
import io.github.gvpoliveira.apptreino.model.PlanoCorrida;
import io.github.gvpoliveira.apptreino.model.enums.TipoCorrida;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * As contas da página de corrida: o resumo por semana e os alertas de dor. Não acessa o banco
 * (recebe as corridas prontas), então dá pra testar com dados montados na mão.
 * <p>
 * Os alertas seguem a "regra da dor" que fisioterapeutas usam com corredores: até 3/10 durante a
 * corrida, e normal na manhã seguinte, pode progredir; acima disso, ou pior no dia seguinte, volta
 * ao volume da semana anterior; piorando por duas semanas seguidas, para de progredir e procura avaliação.
 * <p>
 * Não tem alerta de volume (a regra dos 10% por semana) de propósito: quem define a progressão
 * é o plano da professora, e com volume baixo, no começo, qualquer corrida a mais passa dos 10%.
 * A variação aparece no resumo da semana, como informação.
 */
final class ResumoDeCorridas {

    /** Quantas semanas o resumo mostra, contando a atual. */
    static final int SEMANAS_NO_RESUMO = 12;

    /** Acima disso, a dor pede segurar o volume. */
    static final int DOR_LIMITE = 3;

    /** Uma dor mais antiga que isso não gera mais alerta. */
    private static final int DIAS_DO_ALERTA = 14;

    private static final DateTimeFormatter DIA_MES = DateTimeFormatter.ofPattern("dd/MM");

    private ResumoDeCorridas() {
    }

    /**
     * Uma linha por semana, da mais antiga pra mais nova: da semana da primeira corrida (no máximo
     * 12 semanas pra trás) até a atual. Semanas sem corrida entram zeradas, pra a pausa aparecer.
     */
    static List<ResumoDaSemana> semanas(List<Corrida> corridas, LocalDate hoje) {
        if (corridas.isEmpty()) {
            return List.of();
        }
        Map<LocalDate, List<Corrida>> porSemana = corridas.stream()
                .collect(Collectors.groupingBy(c -> PlanoCorrida.segundaDaSemana(c.getData())));
        LocalDate atual = PlanoCorrida.segundaDaSemana(hoje);
        LocalDate primeiraCorrida = porSemana.keySet().stream().min(Comparator.naturalOrder()).orElseThrow();
        LocalDate inicio = primeiraCorrida.isAfter(atual.minusWeeks(SEMANAS_NO_RESUMO - 1L))
                ? primeiraCorrida : atual.minusWeeks(SEMANAS_NO_RESUMO - 1L);

        List<ResumoDaSemana> semanas = new ArrayList<>();
        for (LocalDate semana = inicio; !semana.isAfter(atual); semana = semana.plusWeeks(1)) {
            List<Corrida> daSemana = porSemana.getOrDefault(semana, List.of());
            double km = somaKm(daSemana);
            double kmAnterior = somaKm(porSemana.getOrDefault(semana.minusWeeks(1), List.of()));
            Integer variacao = kmAnterior > 0 ? (int) Math.round((km - kmAnterior) / kmAnterior * 100) : null;
            semanas.add(new ResumoDaSemana(semana, daSemana.size(), arredondar(km),
                    daSemana.stream().mapToInt(Corrida::getDuracaoSeg).sum(), paceDasLeves(daSemana),
                    daSemana.stream().map(Corrida::getDistanciaKm).max(Comparator.naturalOrder()).orElse(null),
                    variacao, dorMaxima(daSemana)));
        }
        return semanas;
    }

    /**
     * Os alertas de dor. corridas vem da mais nova pra mais antiga, e semanas como sai de {@link #semanas}.
     * Olha só a corrida mais recente com dor informada: se ela já veio boa, a dor de antes passou.
     */
    static List<Alerta> alertas(List<Corrida> corridas, List<ResumoDaSemana> semanas, LocalDate hoje) {
        List<Alerta> alertas = new ArrayList<>();
        corridas.stream()
                .filter(c -> !c.getData().isBefore(hoje.minusDays(DIAS_DO_ALERTA - 1L)))
                .filter(c -> c.getDorNivel() != null || c.getDorDiaSeguinte() != null)
                .findFirst()
                .flatMap(ResumoDeCorridas::alertaDaCorrida)
                .ifPresent(alertas::add);
        dorSubindo(semanas).ifPresent(alertas::add);
        return alertas;
    }

    private static Optional<Alerta> alertaDaCorrida(Corrida c) {
        Integer durante = c.getDorNivel();
        Integer depois = c.getDorDiaSeguinte();
        String dia = c.getData().format(DIA_MES);
        if (depois != null && (depois > DOR_LIMITE || (durante != null && depois > durante))) {
            String comparacao = durante != null && depois > durante ? ", pior que durante a corrida (" + durante + "/10)" : "";
            return Optional.of(new Alerta("DOR_DIA_SEGUINTE",
                    "No dia seguinte à corrida de " + dia + ", a dor foi " + depois + "/10" + comparacao
                            + ". Pela regra da dor, volte ao volume da semana anterior antes de avançar.",
                    c.getId()));
        }
        if (durante != null && durante > DOR_LIMITE) {
            return Optional.of(new Alerta("DOR_ALTA",
                    "Dor " + durante + "/10" + locais(c) + " na corrida de " + dia
                            + ". Acima de 3, a regra da dor é voltar ao volume da semana anterior.",
                    c.getId()));
        }
        return Optional.empty();
    }

    /**
     * A dor máxima subiu duas semanas seguidas. Usa as três últimas semanas; se a semana atual
     * ainda não teve corrida, as três anteriores a ela.
     */
    private static Optional<Alerta> dorSubindo(List<ResumoDaSemana> semanas) {
        List<ResumoDaSemana> consideradas = semanas;
        if (!consideradas.isEmpty() && consideradas.getLast().corridas() == 0) {
            consideradas = consideradas.subList(0, consideradas.size() - 1);
        }
        if (consideradas.size() < 3) {
            return Optional.empty();
        }
        List<Integer> dores = consideradas.subList(consideradas.size() - 3, consideradas.size()).stream()
                .map(ResumoDaSemana::dorMaxima).toList();
        if (dores.contains(null) || !(dores.get(0) < dores.get(1) && dores.get(1) < dores.get(2))) {
            return Optional.empty();
        }
        return Optional.of(new Alerta("DOR_SUBINDO",
                "A dor subiu duas semanas seguidas (" + dores.get(0) + " → " + dores.get(1) + " → " + dores.get(2)
                        + "). Pare de aumentar o volume e procure uma avaliação com fisioterapeuta.",
                null));
    }

    private static String locais(Corrida c) {
        List<String> nomes = c.getDorLocais().stream().sorted().map(local -> switch (local) {
            case TORNOZELO -> "tornozelo";
            case JOELHO -> "joelho";
            case OUTRO -> Objects.requireNonNullElse(c.getDorOutroLocal(), "outro local");
        }).toList();
        return nomes.isEmpty() ? "" : " (" + String.join(" e ", nomes) + ")";
    }

    private static double somaKm(List<Corrida> corridas) {
        return corridas.stream().mapToDouble(Corrida::getDistanciaKm).sum();
    }

    /** Tempo total ÷ distância total das corridas leves: uma corrida mais longa pesa mais, como deve. */
    private static Integer paceDasLeves(List<Corrida> corridas) {
        List<Corrida> leves = corridas.stream().filter(c -> c.getTipo() == TipoCorrida.LEVE).toList();
        double km = somaKm(leves);
        return km > 0 ? (int) Math.round(leves.stream().mapToInt(Corrida::getDuracaoSeg).sum() / km) : null;
    }

    private static Integer dorMaxima(List<Corrida> corridas) {
        return corridas.stream()
                .flatMap(c -> Stream.of(c.getDorNivel(), c.getDorDiaSeguinte()))
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder())
                .orElse(null);
    }

    private static double arredondar(double km) {
        return Math.round(km * 100) / 100.0;
    }
}
