package io.github.gvpoliveira.apptreino.service;

import io.github.gvpoliveira.apptreino.dto.InicioAlunoResponse;
import io.github.gvpoliveira.apptreino.dto.InicioAlunoResponse.Dia;
import io.github.gvpoliveira.apptreino.dto.InicioAlunoResponse.ProximoTreino;
import io.github.gvpoliveira.apptreino.dto.InicioAlunoResponse.RotinaResumo;
import io.github.gvpoliveira.apptreino.dto.InicioAlunoResponse.Semana;
import io.github.gvpoliveira.apptreino.dto.InicioAlunoResponse.TreinoResumo;
import io.github.gvpoliveira.apptreino.dto.InicioAlunoResponse.UltimoFeito;
import io.github.gvpoliveira.apptreino.exception.RecursoNaoEncontradoException;
import io.github.gvpoliveira.apptreino.model.Rotina;
import io.github.gvpoliveira.apptreino.model.Sessao;
import io.github.gvpoliveira.apptreino.model.Treino;
import io.github.gvpoliveira.apptreino.model.enums.StatusDia;
import io.github.gvpoliveira.apptreino.repository.RotinaRepository;
import io.github.gvpoliveira.apptreino.repository.SessaoRepository;
import io.github.gvpoliveira.apptreino.repository.UltimaDataDoTreino;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** Monta a tela de início do aluno: próximo treino, semana e rotina ativa. */
@Service
public class InicioAlunoService {

    private final RotinaRepository rotinaRepository;
    private final SessaoRepository sessaoRepository;
    private final Clock clock;

    public InicioAlunoService(RotinaRepository rotinaRepository, SessaoRepository sessaoRepository, Clock clock) {
        this.rotinaRepository = rotinaRepository;
        this.sessaoRepository = sessaoRepository;
        this.clock = clock;
    }

    // readOnly: avisa o Hibernate que nada vai ser alterado (ele pula a checagem de mudanças)
    @Transactional(readOnly = true)
    public InicioAlunoResponse montar(Long alunoId) {
        Rotina rotina = rotinaRepository.findByAlunoIdAndAtivaTrue(alunoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Você ainda não tem uma rotina. Peça pra sua professora montar uma."));
        List<Treino> treinos = rotina.getTreinos();
        if (treinos.isEmpty()) {
            throw new RecursoNaoEncontradoException("Sua rotina ainda não tem treinos.");
        }

        LocalDate hoje = LocalDate.now(clock);
        boolean treinouHoje = sessaoRepository.existsByAlunoIdAndData(alunoId, hoje);
        Optional<Sessao> ultimaSessao =
                sessaoRepository.findFirstByAlunoIdAndTreinoRotinaIdOrderByDataDescIdDesc(alunoId, rotina.getId());

        Treino proximo = switch (rotina.getTipoDivisao()) {
            case SEQUENCIA -> RegrasDaRotina.proximoDaSequencia(treinos, ultimaSessao.map(Sessao::getTreino));
            case DIA_DA_SEMANA -> RegrasDaRotina.proximoPorDiaDaSemana(treinos, hoje, treinouHoje);
        };

        return new InicioAlunoResponse(
                new ProximoTreino(proximo.getId(), proximo.getLetra(), proximo.getNome(),
                        proximo.totalExercicios(), proximo.totalSeries()),
                treinouHoje,
                ultimaSessao.map(InicioAlunoService::ultimoFeito).orElse(null),
                semana(alunoId, rotina, hoje),
                rotinaResumo(alunoId, rotina, proximo));
    }

    private static UltimoFeito ultimoFeito(Sessao sessao) {
        Treino treino = sessao.getTreino();
        return new UltimoFeito(treino.getLetra(), treino.getNome(), sessao.getData());
    }

    private Semana semana(Long alunoId, Rotina rotina, LocalDate hoje) {
        Set<DayOfWeek> diasComTreinoMarcado = rotina.getTreinos().stream()
                .map(Treino::getDiaSemana)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        LocalDate segunda = RegrasDaRotina.segundaDaSemana(hoje);
        Set<LocalDate> datasComSessao = sessaoRepository.buscarDatasComTreino(alunoId, segunda, segunda.plusDays(6));

        List<Dia> dias = RegrasDaRotina.diasDaSemana(rotina.getTipoDivisao(), diasComTreinoMarcado, datasComSessao,
                hoje, rotina.getDataInicio());
        int feitos = (int) dias.stream().filter(dia -> dia.status() == StatusDia.TREINOU).count();
        return new Semana(rotina.getTreinosPorSemana(), feitos, dias);
    }

    private RotinaResumo rotinaResumo(Long alunoId, Rotina rotina, Treino proximo) {
        Map<Long, LocalDate> ultimaDataPorTreino = sessaoRepository.buscarUltimaDataPorTreino(alunoId, rotina.getId())
                .stream()
                .collect(Collectors.toMap(UltimaDataDoTreino::treinoId, UltimaDataDoTreino::data));

        List<TreinoResumo> treinos = rotina.getTreinos().stream()
                .map(treino -> new TreinoResumo(treino.getId(), treino.getLetra(), treino.getNome(),
                        treino.totalExercicios(), ultimaDataPorTreino.get(treino.getId()),
                        treino.getId().equals(proximo.getId())))
                .toList();

        return new RotinaResumo(rotina.getId(), rotina.getNome(), rotina.getObjetivo(), rotina.getTipoDivisao(),
                rotina.getOrientacoes(), treinos);
    }
}
