package io.github.gvpoliveira.apptreino.service;

import io.github.gvpoliveira.apptreino.dto.AlunoRef;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.AbaixoDaFaixa;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.Atencao;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.CardioPorTipo;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.CardioResumo;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.DorRelatada;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.Estagnado;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.EvolucaoExercicio;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.Frequencia;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.Ponto;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.Recorde;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.SemanaDeTreino;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.SerieDoDia;
import io.github.gvpoliveira.apptreino.dto.Periodo;
import io.github.gvpoliveira.apptreino.model.Cardio;
import io.github.gvpoliveira.apptreino.model.Exercicio;
import io.github.gvpoliveira.apptreino.model.SerieFeita;
import io.github.gvpoliveira.apptreino.model.Sessao;
import io.github.gvpoliveira.apptreino.model.enums.TipoCardio;
import io.github.gvpoliveira.apptreino.model.enums.TipoSerie;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

/**
 * As contas das estatísticas, a partir dos treinos registrados.
 * Classe sem Spring e sem banco, pra testar com teste unitário puro: quem busca os dados é o EstatisticasService.
 * <p>
 * Só as séries de trabalho entram na evolução: o aquecimento muda de um dia pro outro e não mostra progresso.
 */
final class CalculoDeEstatisticas {

    /** A partir de quantos treinos seguidos sem passar da mesma carga o exercício conta como estagnado. */
    static final int TREINOS_PRA_ESTAGNAR = 4;

    private CalculoDeEstatisticas() {
    }

    /**
     * @param sessoes     todos os treinos do aluno, do mais antigo pro mais novo (o recorde e a estagnação
     *                    olham a história inteira, não só o período)
     * @param metaSemanal treinos por semana da rotina ativa, ou null
     */
    static EstatisticasResponse calcular(AlunoRef aluno, List<Sessao> sessoes, Integer metaSemanal,
                                         Periodo periodo, LocalDate hoje) {
        LocalDate primeiroTreino = sessoes.isEmpty() ? null : sessoes.getFirst().getData();
        LocalDate inicio = periodo.inicio(hoje, primeiroTreino);
        List<Sessao> doPeriodo = sessoes.stream()
                .filter(s -> !s.getData().isBefore(inicio) && !s.getData().isAfter(hoje))
                .toList();

        Map<Exercicio, List<TreinoDoExercicio>> historia = historiaPorExercicio(sessoes);

        return new EstatisticasResponse(
                aluno, periodo, inicio, hoje,
                frequencia(doPeriodo, metaSemanal, inicio, hoje),
                evolucao(historia, inicio, hoje),
                new Atencao(estagnados(historia, inicio, hoje), abaixoDaFaixa(historia, inicio, hoje), dores(doPeriodo)),
                cardio(doPeriodo));
    }

    // ---------- Frequência ----------

    private static Frequencia frequencia(List<Sessao> doPeriodo, Integer meta, LocalDate inicio, LocalDate fim) {
        Map<LocalDate, Integer> porSemana = new LinkedHashMap<>();
        for (LocalDate segunda = segundaDe(inicio); !segunda.isAfter(fim); segunda = segunda.plusWeeks(1)) {
            porSemana.put(segunda, 0);
        }
        doPeriodo.forEach(s -> porSemana.merge(segundaDe(s.getData()), 1, Integer::sum));

        List<SemanaDeTreino> semanas = porSemana.entrySet().stream()
                .map(e -> new SemanaDeTreino(e.getKey(), e.getValue()))
                .toList();
        // Semanas "de verdade" do período (28 dias = 4 semanas), pra semana pela metade não puxar a média pra baixo
        double semanasNoPeriodo = Math.max(1.0, (ChronoUnit.DAYS.between(inicio, fim) + 1) / 7.0);
        double media = Math.round(doPeriodo.size() / semanasNoPeriodo * 10) / 10.0;
        return new Frequencia(meta, doPeriodo.size(), media, semanas);
    }

    private static LocalDate segundaDe(LocalDate data) {
        return data.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    // ---------- Evolução e recordes ----------

    /** Um treino em que o exercício foi feito: as séries de trabalho e a melhor delas. */
    private record TreinoDoExercicio(LocalDate data, List<SerieFeita> trabalho, SerieFeita melhor) {

        boolean noPeriodo(LocalDate inicio, LocalDate fim) {
            return !data.isBefore(inicio) && !data.isAfter(fim);
        }
    }

    /** Melhor série: a de mais carga; empatou, a de mais repetições. */
    private static final Comparator<SerieFeita> MELHOR = Comparator.comparingDouble(SerieFeita::getCarga)
            .thenComparingInt(SerieFeita::getReps);

    private static Map<Exercicio, List<TreinoDoExercicio>> historiaPorExercicio(List<Sessao> sessoes) {
        Map<Exercicio, List<TreinoDoExercicio>> historia = new LinkedHashMap<>();
        for (Sessao sessao : sessoes) {
            Map<Exercicio, List<SerieFeita>> trabalhoDoDia = new LinkedHashMap<>();
            for (SerieFeita serie : sessao.getSeries()) {
                if (serie.getPrevistoTipo() == TipoSerie.TRABALHO) {
                    trabalhoDoDia.computeIfAbsent(serie.getExercicio(), e -> new ArrayList<>()).add(serie);
                }
            }
            trabalhoDoDia.forEach((exercicio, trabalho) -> historia
                    .computeIfAbsent(exercicio, e -> new ArrayList<>())
                    .add(new TreinoDoExercicio(sessao.getData(), trabalho, trabalho.stream().max(MELHOR).orElseThrow())));
        }
        return historia;
    }

    /** Exercício sem peso em toda a história (carga sempre 0): a evolução é em repetições. */
    private static boolean semCarga(List<TreinoDoExercicio> treinos) {
        return treinos.stream().allMatch(t -> t.melhor().getCarga() == 0);
    }

    private static List<EvolucaoExercicio> evolucao(Map<Exercicio, List<TreinoDoExercicio>> historia,
                                                    LocalDate inicio, LocalDate fim) {
        List<EvolucaoExercicio> exercicios = new ArrayList<>();
        historia.forEach((exercicio, treinos) -> {
            List<TreinoDoExercicio> doPeriodo = treinos.stream().filter(t -> t.noPeriodo(inicio, fim)).toList();
            if (doPeriodo.isEmpty()) {
                return;
            }
            boolean semCarga = semCarga(treinos);
            List<Ponto> pontos = doPeriodo.stream().map(CalculoDeEstatisticas::ponto).toList();
            SerieFeita recorde = treinos.stream().map(TreinoDoExercicio::melhor).max(MELHOR).orElseThrow();
            LocalDate dataDoRecorde = treinos.stream().filter(t -> t.melhor() == recorde)
                    .findFirst().orElseThrow().data();

            Double variacao = null;
            if (pontos.size() > 1) {
                Ponto primeiro = pontos.getFirst();
                Ponto ultimo = pontos.getLast();
                variacao = semCarga ? (double) (ultimo.reps() - primeiro.reps()) : ultimo.carga() - primeiro.carga();
            }
            exercicios.add(new EvolucaoExercicio(exercicio.getId(), exercicio.getNome(), exercicio.isCargaPorHalter(),
                    semCarga, pontos, new Recorde(dataDoRecorde, recorde.getCarga(), recorde.getReps()), variacao));
        });
        // Os mais feitos primeiro: são os que têm mais o que mostrar
        exercicios.sort(Comparator.comparingInt((EvolucaoExercicio e) -> e.pontos().size()).reversed()
                .thenComparing(EvolucaoExercicio::nome));
        return exercicios;
    }

    private static Ponto ponto(TreinoDoExercicio treino) {
        List<SerieDoDia> series = treino.trabalho().stream()
                .map(s -> new SerieDoDia(s.getCarga(), s.getReps()))
                .toList();
        return new Ponto(treino.data(), treino.melhor().getCarga(), treino.melhor().getReps(), series);
    }

    // ---------- Pontos de atenção ----------

    /**
     * Exercícios feitos no período que estão há {@link #TREINOS_PRA_ESTAGNAR} treinos ou mais sem passar da
     * mesma carga. Conta a partir do último treino em que a carga passou da maior até então.
     */
    private static List<Estagnado> estagnados(Map<Exercicio, List<TreinoDoExercicio>> historia,
                                              LocalDate inicio, LocalDate fim) {
        List<Estagnado> estagnados = new ArrayList<>();
        historia.forEach((exercicio, treinos) -> {
            if (semCarga(treinos) || !treinos.getLast().noPeriodo(inicio, fim)) {
                return;
            }
            // "Subir" é passar da maior carga desde a última subida: baixar e voltar pro mesmo peso não conta
            int ultimaSubida = 0;
            double teto = treinos.getFirst().melhor().getCarga();
            for (int i = 1; i < treinos.size(); i++) {
                if (treinos.get(i).melhor().getCarga() > teto) {
                    ultimaSubida = i;
                    teto = treinos.get(i).melhor().getCarga();
                }
            }
            int semSubir = treinos.size() - ultimaSubida;
            if (semSubir >= TREINOS_PRA_ESTAGNAR) {
                estagnados.add(new Estagnado(exercicio.getNome(), exercicio.isCargaPorHalter(), semSubir, teto));
            }
        });
        estagnados.sort(Comparator.comparingInt(Estagnado::treinos).reversed().thenComparing(Estagnado::exercicio));
        return estagnados;
    }

    /**
     * Exercícios em que, em pelo menos metade dos treinos do período (e no mínimo 2), a média de repetições
     * das séries de trabalho ficou abaixo do mínimo previsto.
     */
    private static List<AbaixoDaFaixa> abaixoDaFaixa(Map<Exercicio, List<TreinoDoExercicio>> historia,
                                                     LocalDate inicio, LocalDate fim) {
        List<AbaixoDaFaixa> lista = new ArrayList<>();
        historia.forEach((exercicio, treinos) -> {
            List<TreinoDoExercicio> doPeriodo = treinos.stream().filter(t -> t.noPeriodo(inicio, fim)).toList();
            long vezes = doPeriodo.stream().filter(CalculoDeEstatisticas::ficouAbaixo).count();
            if (vezes < 2 || vezes * 2 < doPeriodo.size()) {
                return;
            }
            double media = doPeriodo.stream().flatMap(t -> t.trabalho().stream())
                    .mapToInt(SerieFeita::getReps).average().orElseThrow();
            SerieFeita referencia = doPeriodo.getLast().trabalho().getFirst();
            lista.add(new AbaixoDaFaixa(exercicio.getNome(), (int) vezes, doPeriodo.size(),
                    Math.round(media * 10) / 10.0, referencia.getPrevistoRepsMin(), referencia.getPrevistoRepsMax()));
        });
        return lista;
    }

    private static boolean ficouAbaixo(TreinoDoExercicio treino) {
        double reps = treino.trabalho().stream().mapToInt(SerieFeita::getReps).average().orElseThrow();
        double minimo = treino.trabalho().stream().mapToInt(SerieFeita::getPrevistoRepsMin).average().orElseThrow();
        return reps < minimo;
    }

    /** Treinos do período com dor relatada (nível 1 ou mais), do mais novo pro mais antigo. */
    private static List<DorRelatada> dores(List<Sessao> doPeriodo) {
        return doPeriodo.stream()
                .filter(s -> s.getDorNivel() != null && s.getDorNivel() > 0)
                .sorted(Comparator.comparing(Sessao::getData).reversed())
                .map(s -> new DorRelatada(s.getData(), s.getTreino().getLetra(), s.getTreino().getNome(),
                        // Cópia da lista: a do Hibernate só carrega dentro da transação, e o JSON é montado depois
                        s.getDorNivel(), new TreeSet<>(s.getDorLocais()), s.getDorOutroLocal()))
                .toList();
    }

    // ---------- Cardio ----------

    private static CardioResumo cardio(List<Sessao> doPeriodo) {
        Map<TipoCardio, int[]> porTipo = new EnumMap<>(TipoCardio.class); // {vezes, minutos}
        for (Sessao sessao : doPeriodo) {
            for (Cardio cardio : sessao.getCardios()) {
                int[] soma = porTipo.computeIfAbsent(cardio.getTipo(), t -> new int[2]);
                soma[0]++;
                soma[1] += cardio.getMinutos();
            }
        }
        List<CardioPorTipo> lista = porTipo.entrySet().stream()
                .map(e -> new CardioPorTipo(e.getKey(), e.getValue()[0], e.getValue()[1]))
                .sorted(Comparator.comparingInt(CardioPorTipo::minutos).reversed())
                .toList();
        return new CardioResumo(lista.stream().mapToInt(CardioPorTipo::vezes).sum(),
                lista.stream().mapToInt(CardioPorTipo::minutos).sum(), lista);
    }
}
