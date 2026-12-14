package io.github.gvpoliveira.apptreino.service;

import io.github.gvpoliveira.apptreino.dto.InicioAlunoResponse;
import io.github.gvpoliveira.apptreino.dto.InicioAlunoResponse.ProximoTreino;
import io.github.gvpoliveira.apptreino.dto.InicioAlunoResponse.RotinaResumo;
import io.github.gvpoliveira.apptreino.dto.InicioAlunoResponse.TreinoResumo;
import io.github.gvpoliveira.apptreino.dto.InicioAlunoResponse.UltimoFeito;
import io.github.gvpoliveira.apptreino.exception.RecursoNaoEncontradoException;
import io.github.gvpoliveira.apptreino.model.Rotina;
import io.github.gvpoliveira.apptreino.model.Sessao;
import io.github.gvpoliveira.apptreino.model.Treino;
import io.github.gvpoliveira.apptreino.repository.RotinaRepository;
import io.github.gvpoliveira.apptreino.repository.SessaoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** Monta a tela de início do aluno: próximo treino, semana e rotina ativa. */
@Service
public class InicioAlunoService {

    private final RotinaRepository rotinaRepository;
    private final SessaoRepository sessaoRepository;
    private final SituacaoDoAluno situacao;
    private final Clock clock;

    public InicioAlunoService(RotinaRepository rotinaRepository, SessaoRepository sessaoRepository,
                              SituacaoDoAluno situacao, Clock clock) {
        this.rotinaRepository = rotinaRepository;
        this.sessaoRepository = sessaoRepository;
        this.situacao = situacao;
        this.clock = clock;
    }

    // readOnly: avisa o Hibernate que nada vai ser alterado (ele pula a checagem de mudanças)
    @Transactional(readOnly = true)
    public InicioAlunoResponse montar(Long alunoId) {
        Rotina rotina = rotinaRepository.findByAlunoIdAndAtivaTrue(alunoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException(
                        "Você ainda não tem uma rotina. Peça pra sua professora montar uma."));
        LocalDate hoje = LocalDate.now(clock);
        Treino proximo = situacao.proximoTreino(alunoId, rotina, hoje)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Sua rotina ainda não tem treinos. Assim que a professora montar, eles aparecem aqui."));

        return new InicioAlunoResponse(
                new ProximoTreino(proximo.getId(), proximo.getLetra(), proximo.getNome(),
                        proximo.totalExercicios(), proximo.totalSeries(), proximo.getDiaSemana()),
                sessaoRepository.existsByAlunoIdAndData(alunoId, hoje),
                situacao.ultimaSessaoNaRotina(alunoId, rotina).map(InicioAlunoService::ultimoFeito).orElse(null),
                situacao.semana(alunoId, rotina, hoje),
                rotinaResumo(alunoId, rotina, proximo));
    }

    private static UltimoFeito ultimoFeito(Sessao sessao) {
        Treino treino = sessao.getTreino();
        return new UltimoFeito(treino.getLetra(), treino.getNome(), sessao.getData());
    }

    private RotinaResumo rotinaResumo(Long alunoId, Rotina rotina, Treino proximo) {
        Map<Long, LocalDate> ultimaDataPorTreino = situacao.ultimaDataPorTreino(alunoId, rotina);
        List<TreinoResumo> treinos = rotina.getTreinos().stream()
                .map(treino -> new TreinoResumo(treino.getId(), treino.getLetra(), treino.getNome(),
                        treino.totalExercicios(), ultimaDataPorTreino.get(treino.getId()),
                        treino.getId().equals(proximo.getId())))
                .toList();

        return new RotinaResumo(rotina.getId(), rotina.getNome(), rotina.getObjetivo(), rotina.getTipoDivisao(),
                rotina.getOrientacoes(), treinos);
    }
}
