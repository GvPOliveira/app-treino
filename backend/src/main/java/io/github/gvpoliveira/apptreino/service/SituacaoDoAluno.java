package io.github.gvpoliveira.apptreino.service;

import io.github.gvpoliveira.apptreino.dto.Semana;
import io.github.gvpoliveira.apptreino.dto.Semana.Dia;
import io.github.gvpoliveira.apptreino.model.Rotina;
import io.github.gvpoliveira.apptreino.model.Sessao;
import io.github.gvpoliveira.apptreino.model.Treino;
import io.github.gvpoliveira.apptreino.model.enums.StatusDia;
import io.github.gvpoliveira.apptreino.repository.SessaoRepository;
import io.github.gvpoliveira.apptreino.repository.UltimaDataDoTreino;
import org.springframework.stereotype.Component;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Como o aluno está na rotina: próximo treino, semana e última data de cada treino.
 * <p>
 * O aluno vê isso no início dele, e a professora vê o mesmo na ficha do aluno e na
 * rotina. Por isso as contas ficam aqui, num lugar só, e os dois services usam.
 */
@Component
class SituacaoDoAluno {

    private final SessaoRepository sessaoRepository;

    SituacaoDoAluno(SessaoRepository sessaoRepository) {
        this.sessaoRepository = sessaoRepository;
    }

    /** O próximo treino da rotina. Vazio se a rotina ainda não tem treinos. */
    Optional<Treino> proximoTreino(Long alunoId, Rotina rotina, LocalDate hoje) {
        List<Treino> treinos = rotina.getTreinos();
        if (treinos.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(switch (rotina.getTipoDivisao()) {
            case SEQUENCIA -> RegrasDaRotina.proximoDaSequencia(treinos, ultimaSessaoNaRotina(alunoId, rotina)
                    .map(Sessao::getTreino));
            case DIA_DA_SEMANA -> RegrasDaRotina.proximoPorDiaDaSemana(treinos, hoje,
                    sessaoRepository.existsByAlunoIdAndData(alunoId, hoje));
        });
    }

    Optional<Sessao> ultimaSessaoNaRotina(Long alunoId, Rotina rotina) {
        return sessaoRepository.findFirstByAlunoIdAndTreinoRotinaIdOrderByDataDescIdDesc(alunoId, rotina.getId());
    }

    Semana semana(Long alunoId, Rotina rotina, LocalDate hoje) {
        Set<DayOfWeek> diasComTreinoMarcado = rotina.getTreinos().stream()
                .map(Treino::getDiaSemana)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        LocalDate segunda = RegrasDaRotina.segundaDaSemana(hoje);
        Set<LocalDate> datasComSessao = sessaoRepository.buscarDatasComTreino(alunoId, segunda, segunda.plusDays(6));

        List<Dia> dias = RegrasDaRotina.diasDaSemana(rotina.getTipoDivisao(), diasComTreinoMarcado, datasComSessao,
                hoje, rotina.getDataInicio());
        int feitos = (int) dias.stream().filter(dia -> dia.status() == StatusDia.TREINOU).count();
        return new Semana(rotina.metaSemanal(), feitos, dias);
    }

    /** Id do treino → última data em que o aluno fez esse treino. Treino nunca feito não aparece. */
    Map<Long, LocalDate> ultimaDataPorTreino(Long alunoId, Rotina rotina) {
        return sessaoRepository.buscarUltimaDataPorTreino(alunoId, rotina.getId()).stream()
                .collect(Collectors.toMap(UltimaDataDoTreino::treinoId, UltimaDataDoTreino::data));
    }
}
