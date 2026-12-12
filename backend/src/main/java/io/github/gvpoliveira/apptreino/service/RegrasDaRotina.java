package io.github.gvpoliveira.apptreino.service;

import io.github.gvpoliveira.apptreino.dto.InicioAlunoResponse.Dia;
import io.github.gvpoliveira.apptreino.model.Treino;
import io.github.gvpoliveira.apptreino.model.enums.StatusDia;
import io.github.gvpoliveira.apptreino.model.enums.TipoDivisao;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Regras da tela de início que não dependem de banco nem de Spring:
 * qual é o próximo treino e como fica cada dia da semana.
 * <p>
 * Ficam separadas do service justamente pra poder testar com teste unitário
 * puro (RegrasDaRotinaTest), passando a data de "hoje" que quiser.
 */
final class RegrasDaRotina {

    private RegrasDaRotina() {
    }

    /**
     * Rotina SEQUENCIA: o próximo é o seguinte ao último feito; depois do último, volta pro primeiro.
     * Faltar um dia não muda a ordem. Usa a ordem (e não o id) pra continuar funcionando
     * mesmo se o último treino feito for tirado da rotina.
     *
     * @param treinos treinos da rotina, em ordem (não vazia)
     */
    static Treino proximoDaSequencia(List<Treino> treinos, Optional<Treino> ultimoFeito) {
        if (ultimoFeito.isEmpty()) {
            return treinos.getFirst();
        }
        int ordemDoUltimo = ultimoFeito.get().getOrdem();
        return treinos.stream()
                .filter(treino -> treino.getOrdem() > ordemDoUltimo)
                .findFirst()
                .orElse(treinos.getFirst());
    }

    /**
     * Rotina DIA_DA_SEMANA: o próximo é o treino de hoje. Se hoje não tem treino,
     * ou se o aluno já treinou hoje, é o do próximo dia que tiver treino.
     *
     * @param treinos treinos da rotina, em ordem (não vazia)
     */
    static Treino proximoPorDiaDaSemana(List<Treino> treinos, LocalDate hoje, boolean treinouHoje) {
        LocalDate dia = treinouHoje ? hoje.plusDays(1) : hoje;
        for (int i = 0; i < 7; i++) {
            DayOfWeek diaDaSemana = dia.getDayOfWeek();
            Optional<Treino> treinoDoDia = treinos.stream()
                    .filter(treino -> treino.getDiaSemana() == diaDaSemana)
                    .findFirst();
            if (treinoDoDia.isPresent()) {
                return treinoDoDia.get();
            }
            dia = dia.plusDays(1);
        }
        return treinos.getFirst(); // nenhum treino com dia marcado
    }

    /**
     * Os 7 dias da semana de hoje, de segunda a domingo.
     * <ul>
     *   <li>TREINOU: tem sessão registrada no dia (vale pras duas divisões);</li>
     *   <li>HOJE: é hoje e ainda não treinou;</li>
     *   <li>FALTOU / PREVISTO: só na DIA_DA_SEMANA, dia com treino marcado, já passado ou ainda por vir
     *       (dias antes do início da rotina não contam como falta);</li>
     *   <li>SEM_TREINO: o resto.</li>
     * </ul>
     */
    static List<Dia> diasDaSemana(TipoDivisao tipoDivisao, Set<DayOfWeek> diasComTreinoMarcado,
                                  Set<LocalDate> datasComSessao, LocalDate hoje, LocalDate inicioDaRotina) {
        LocalDate segunda = segundaDaSemana(hoje);
        List<Dia> dias = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            LocalDate data = segunda.plusDays(i);
            dias.add(new Dia(data, status(data, tipoDivisao, diasComTreinoMarcado, datasComSessao, hoje, inicioDaRotina)));
        }
        return dias;
    }

    /** A semana começa na segunda. Se hoje já é segunda, é hoje mesmo. */
    static LocalDate segundaDaSemana(LocalDate data) {
        return data.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    private static StatusDia status(LocalDate data, TipoDivisao tipoDivisao, Set<DayOfWeek> diasComTreinoMarcado,
                                    Set<LocalDate> datasComSessao, LocalDate hoje, LocalDate inicioDaRotina) {
        if (datasComSessao.contains(data)) {
            return StatusDia.TREINOU;
        }
        if (data.equals(hoje)) {
            return StatusDia.HOJE;
        }
        boolean temTreinoMarcado = tipoDivisao == TipoDivisao.DIA_DA_SEMANA
                && diasComTreinoMarcado.contains(data.getDayOfWeek())
                && !data.isBefore(inicioDaRotina);
        if (!temTreinoMarcado) {
            return StatusDia.SEM_TREINO;
        }
        return data.isBefore(hoje) ? StatusDia.FALTOU : StatusDia.PREVISTO;
    }
}
