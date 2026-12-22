package io.github.gvpoliveira.apptreino.service;

import io.github.gvpoliveira.apptreino.dto.AlunoRef;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.AbaixoDaFaixa;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.Atencao;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.CardioPorTipo;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.CardioResumo;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.DiaDeTreino;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.DorRelatada;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.Estagnado;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.EvolucaoExercicio;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.Frequencia;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.Ponto;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.QuedaDeVolume;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.Recorde;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.SemanaDeTreino;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.SerieDoDia;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.Situacao;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse.TreinoRef;
import io.github.gvpoliveira.apptreino.dto.Periodo;
import io.github.gvpoliveira.apptreino.model.Cardio;
import io.github.gvpoliveira.apptreino.model.Exercicio;
import io.github.gvpoliveira.apptreino.model.ExercicioTreino;
import io.github.gvpoliveira.apptreino.model.SerieFeita;
import io.github.gvpoliveira.apptreino.model.Sessao;
import io.github.gvpoliveira.apptreino.model.Treino;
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

    /**
     * A partir de quantos treinos seguidos na mesma melhor série (sem passar dela) o exercício fica
     * "sem progresso". Com 3 treinos por semana em A/B/C, cada exercício é feito uma vez por semana:
     * são umas 4 semanas sem subir carga nem repetições.
     */
    static final int TREINOS_PRA_ESTAGNAR = 4;

    /** Queda de volume (em %) entre dois treinos a partir da qual vale avisar: menos que isso é variação normal. */
    static final int QUEDA_DE_VOLUME = 10;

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
        List<EvolucaoExercicio> exercicios = evolucao(historia, inicio, hoje);

        return new EstatisticasResponse(
                aluno, periodo, inicio, hoje,
                frequencia(doPeriodo, metaSemanal, inicio, hoje),
                exercicios,
                new Atencao(estagnados(exercicios), abaixoDaFaixa(historia, inicio, hoje),
                        quedasDeVolume(exercicios), dores(doPeriodo)),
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

        // Os dias com treino, pro calendário (os treinos já vêm em ordem de data)
        Map<LocalDate, List<TreinoRef>> porDia = new LinkedHashMap<>();
        doPeriodo.forEach(s -> porDia.computeIfAbsent(s.getData(), d -> new ArrayList<>()).add(ref(s.getTreino())));
        List<DiaDeTreino> dias = porDia.entrySet().stream()
                .map(e -> new DiaDeTreino(e.getKey(), e.getValue()))
                .toList();
        return new Frequencia(meta, doPeriodo.size(), media, semanas, dias);
    }

    private static TreinoRef ref(Treino treino) {
        return new TreinoRef(treino.getId(), treino.getLetra(), treino.getNome());
    }

    private static LocalDate segundaDe(LocalDate data) {
        return data.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    // ---------- Evolução e recordes ----------

    /** Um treino em que o exercício foi feito: as séries de trabalho e a melhor delas. */
    private record TreinoDoExercicio(LocalDate data, Treino treino, List<SerieFeita> trabalho, SerieFeita melhor) {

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
                    .add(new TreinoDoExercicio(sessao.getData(), sessao.getTreino(), trabalho,
                            trabalho.stream().max(MELHOR).orElseThrow())));
        }
        return historia;
    }

    /** Exercício sem peso em toda a história (carga sempre 0): a evolução é em repetições. */
    private static boolean semCarga(List<TreinoDoExercicio> treinos) {
        return treinos.stream().allMatch(t -> t.melhor().getCarga() == 0);
    }

    /** Um exercício do período e onde ele aparece na rotina, pra ordenar como a professora montou. */
    private record ExercicioNaRotina(EvolucaoExercicio evolucao, Treino treino, int ordemNoTreino) {
    }

    /** A rotina mais nova primeiro; dentro dela, A, B, C; dentro do treino, a ordem dos exercícios. */
    private static final Comparator<ExercicioNaRotina> ORDEM_DA_ROTINA = Comparator
            .comparing((ExercicioNaRotina e) -> e.treino().getRotina().getDataInicio(), Comparator.reverseOrder())
            .thenComparingInt(e -> e.treino().getOrdem())
            .thenComparingInt(ExercicioNaRotina::ordemNoTreino)
            .thenComparing(e -> e.evolucao().nome());

    private static List<EvolucaoExercicio> evolucao(Map<Exercicio, List<TreinoDoExercicio>> historia,
                                                    LocalDate inicio, LocalDate fim) {
        List<ExercicioNaRotina> exercicios = new ArrayList<>();
        historia.forEach((exercicio, treinos) -> {
            List<TreinoDoExercicio> doPeriodo = treinos.stream().filter(t -> t.noPeriodo(inicio, fim)).toList();
            if (doPeriodo.isEmpty()) {
                return;
            }
            boolean semCarga = semCarga(treinos);
            List<Ponto> pontos = doPeriodo.stream().map(CalculoDeEstatisticas::ponto).toList();
            // O recorde é a série que o exercício alcançou na última melhora
            int ultimaMelhora = ultimaMelhora(treinos);
            TreinoDoExercicio doRecorde = treinos.get(ultimaMelhora);
            SerieFeita recorde = doRecorde.melhor();

            Double variacao = null;
            if (pontos.size() > 1) {
                Ponto primeiro = pontos.getFirst();
                Ponto ultimo = pontos.getLast();
                variacao = semCarga ? (double) (ultimo.reps() - primeiro.reps()) : ultimo.carga() - primeiro.carga();
            }
            TreinoDoExercicio maisNovo = doPeriodo.getLast();
            EvolucaoExercicio evolucao = new EvolucaoExercicio(exercicio.getId(), exercicio.getNome(),
                    exercicio.isCargaPorHalter(), exercicio.isPorTempo(), semCarga, ref(maisNovo.treino()),
                    maisNovo.melhor().getPrevistoRepsMin(), maisNovo.melhor().getPrevistoRepsMax(),
                    situacao(treinos, ultimaMelhora, inicio, fim), treinos.size() - ultimaMelhora,
                    pontos, new Recorde(doRecorde.data(), recorde.getCarga(), recorde.getReps()), variacao);
            exercicios.add(new ExercicioNaRotina(evolucao, maisNovo.treino(), ordemNoTreino(maisNovo.treino(), exercicio)));
        });
        return exercicios.stream().sorted(ORDEM_DA_ROTINA).map(ExercicioNaRotina::evolucao).toList();
    }

    private static int ordemNoTreino(Treino treino, Exercicio exercicio) {
        return treino.getExercicios().stream()
                // Pelo id: o do treino pode vir como proxy do Hibernate, e o Exercicio não tem equals
                .filter(e -> e.getExercicio() == exercicio
                        || exercicio.getId() != null && exercicio.getId().equals(e.getExercicio().getId()))
                .mapToInt(ExercicioTreino::getOrdem)
                .min()
                .orElse(Integer.MAX_VALUE); // saiu do treino depois: vai pro fim do grupo
    }

    /**
     * O índice do treino em que a melhor série passou da melhor até então pela última vez (0 se nunca
     * passou da do primeiro treino). "Passar" é ter mais carga, ou a mesma carga com mais repetições:
     * baixar a carga e voltar pro peso de antes não conta.
     */
    private static int ultimaMelhora(List<TreinoDoExercicio> treinos) {
        int ultima = 0;
        SerieFeita melhor = treinos.getFirst().melhor();
        for (int i = 1; i < treinos.size(); i++) {
            if (MELHOR.compare(treinos.get(i).melhor(), melhor) > 0) {
                ultima = i;
                melhor = treinos.get(i).melhor();
            }
        }
        return ultima;
    }

    private static Situacao situacao(List<TreinoDoExercicio> treinos, int ultimaMelhora, LocalDate inicio, LocalDate fim) {
        if (treinos.size() == 1) {
            return Situacao.NOVO;
        }
        if (treinos.size() - ultimaMelhora >= TREINOS_PRA_ESTAGNAR) {
            return Situacao.SEM_PROGRESSO;
        }
        if (ultimaMelhora > 0 && treinos.get(ultimaMelhora).noPeriodo(inicio, fim)) {
            return Situacao.EVOLUINDO;
        }
        return Situacao.MANTENDO;
    }

    private static Ponto ponto(TreinoDoExercicio treino) {
        List<SerieDoDia> series = treino.trabalho().stream()
                .map(s -> new SerieDoDia(s.getCarga(), s.getReps(), s.getSobra()))
                .toList();
        return new Ponto(treino.data(), treino.melhor().getCarga(), treino.melhor().getReps(), series);
    }

    // ---------- Pontos de atenção ----------

    /**
     * Os exercícios do período "sem progresso": {@link #TREINOS_PRA_ESTAGNAR} treinos ou mais na mesma
     * melhor série, sem passar dela (nem em carga, nem em repetições). Os há mais tempo parados primeiro.
     */
    private static List<Estagnado> estagnados(List<EvolucaoExercicio> exercicios) {
        return exercicios.stream()
                .filter(e -> e.situacao() == Situacao.SEM_PROGRESSO)
                .map(e -> new Estagnado(e.id(), e.nome(), e.cargaPorHalter(), e.porTempo(), e.semCarga(),
                        e.treinosSemPassar(), e.recorde().carga(), e.recorde().reps()))
                .sorted(Comparator.comparingInt(Estagnado::treinos).reversed().thenComparing(Estagnado::exercicio))
                .toList();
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
            lista.add(new AbaixoDaFaixa(exercicio.getId(), exercicio.getNome(), exercicio.isPorTempo(), (int) vezes,
                    doPeriodo.size(),
                    Math.round(media * 10) / 10.0, referencia.getPrevistoRepsMin(), referencia.getPrevistoRepsMax()));
        });
        return lista;
    }

    private static boolean ficouAbaixo(TreinoDoExercicio treino) {
        double reps = treino.trabalho().stream().mapToInt(SerieFeita::getReps).average().orElseThrow();
        double minimo = treino.trabalho().stream().mapToInt(SerieFeita::getPrevistoRepsMin).average().orElseThrow();
        return reps < minimo;
    }

    /**
     * Compara o último treino com o anterior. Só vale com o mesmo número de séries (com menos séries, o
     * volume cai por escolha) e sem melhora na melhor série (subir a carga e fazer menos repetições é o esperado).
     */
    private static List<QuedaDeVolume> quedasDeVolume(List<EvolucaoExercicio> exercicios) {
        List<QuedaDeVolume> lista = new ArrayList<>();
        for (EvolucaoExercicio e : exercicios) {
            if (e.pontos().size() < 2) {
                continue;
            }
            Ponto antes = e.pontos().get(e.pontos().size() - 2);
            Ponto depois = e.pontos().getLast();
            boolean melhorou = depois.carga() > antes.carga()
                    || depois.carga() == antes.carga() && depois.reps() > antes.reps();
            double volumeAntes = volume(antes, e.semCarga());
            if (melhorou || antes.series().size() != depois.series().size() || volumeAntes == 0) {
                continue;
            }
            int queda = (int) Math.round((volumeAntes - volume(depois, e.semCarga())) / volumeAntes * 100);
            if (queda >= QUEDA_DE_VOLUME) {
                lista.add(new QuedaDeVolume(e.id(), e.nome(), e.porTempo(), antes.data(), depois.data(),
                        somaReps(antes), somaReps(depois), queda));
            }
        }
        return lista;
    }

    /** Carga × repetições somada nas séries de trabalho do treino; sem carga, só as repetições. */
    static double volume(Ponto ponto, boolean semCarga) {
        return semCarga ? somaReps(ponto)
                : ponto.series().stream().mapToDouble(s -> s.carga() * s.reps()).sum();
    }

    private static int somaReps(Ponto ponto) {
        return ponto.series().stream().mapToInt(SerieDoDia::reps).sum();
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
        Map<TipoCardio, Double> kmPorTipo = kmPorTipo(doPeriodo);
        List<CardioPorTipo> lista = porTipo.entrySet().stream()
                .map(e -> new CardioPorTipo(e.getKey(), e.getValue()[0], e.getValue()[1],
                        kmPorTipo.get(e.getKey())))
                .sorted(Comparator.comparingInt(CardioPorTipo::minutos).reversed())
                .toList();
        return new CardioResumo(lista.stream().mapToInt(CardioPorTipo::vezes).sum(),
                lista.stream().mapToInt(CardioPorTipo::minutos).sum(), lista);
    }

    /** Sem distância nem velocidade (escada, por exemplo), o tipo não entra no mapa. */
    private static Map<TipoCardio, Double> kmPorTipo(List<Sessao> doPeriodo) {
        Map<TipoCardio, Double> km = new EnumMap<>(TipoCardio.class);
        for (Sessao sessao : doPeriodo) {
            for (Cardio cardio : sessao.getCardios()) {
                Double feito = cardio.getDistanciaKm() != null ? cardio.getDistanciaKm()
                        : cardio.getVelocidadeKmh() != null ? cardio.getVelocidadeKmh() * cardio.getMinutos() / 60
                        : null;
                if (feito != null) {
                    km.merge(cardio.getTipo(), feito, Double::sum);
                }
            }
        }
        km.replaceAll((tipo, soma) -> Math.round(soma * 10) / 10.0);
        return km;
    }
}
