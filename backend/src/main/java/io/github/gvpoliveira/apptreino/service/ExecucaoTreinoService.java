package io.github.gvpoliveira.apptreino.service;

import io.github.gvpoliveira.apptreino.dto.CardioDoTreino;
import io.github.gvpoliveira.apptreino.dto.ExecucaoTreinoResponse;
import io.github.gvpoliveira.apptreino.dto.ExecucaoTreinoResponse.ExercicioDoTreino;
import io.github.gvpoliveira.apptreino.dto.ExecucaoTreinoResponse.SerieDoTreino;
import io.github.gvpoliveira.apptreino.dto.ExecucaoTreinoResponse.UltimaExecucao;
import io.github.gvpoliveira.apptreino.exception.RecursoNaoEncontradoException;
import io.github.gvpoliveira.apptreino.model.Exercicio;
import io.github.gvpoliveira.apptreino.model.ExercicioTreino;
import io.github.gvpoliveira.apptreino.model.SerieFeita;
import io.github.gvpoliveira.apptreino.model.Sessao;
import io.github.gvpoliveira.apptreino.model.Treino;
import io.github.gvpoliveira.apptreino.model.enums.TipoSerie;
import io.github.gvpoliveira.apptreino.repository.SessaoRepository;
import io.github.gvpoliveira.apptreino.repository.TreinoRepository;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

/** Monta o treino pronto pra executar, com a última vez que o aluno fez cada exercício. */
@Service
public class ExecucaoTreinoService {

    private final TreinoRepository treinoRepository;
    private final SessaoRepository sessaoRepository;

    public ExecucaoTreinoService(TreinoRepository treinoRepository, SessaoRepository sessaoRepository) {
        this.treinoRepository = treinoRepository;
        this.sessaoRepository = sessaoRepository;
    }

    @Transactional(readOnly = true)
    public ExecucaoTreinoResponse montar(Long alunoId, Long treinoId) {
        Treino treino = treinoRepository.buscarDaRotinaAtiva(treinoId, alunoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Treino não encontrado."));

        List<ExercicioDoTreino> exercicios = treino.getExercicios().stream()
                .map(exercicioTreino -> paraResposta(exercicioTreino, alunoId))
                .toList();
        List<CardioDoTreino> cardios = treino.getCardios().stream().map(CardioDoTreino::de).toList();
        return new ExecucaoTreinoResponse(treino.getId(), treino.getLetra(), treino.getNome(), exercicios, cardios);
    }

    private ExercicioDoTreino paraResposta(ExercicioTreino exercicioTreino, Long alunoId) {
        Exercicio exercicio = exercicioTreino.getExercicio();
        List<SerieDoTreino> series = exercicioTreino.getSeries().stream()
                .map(serie -> new SerieDoTreino(serie.getId(), serie.getOrdem(), serie.getTipo(), serie.getRepsMin(),
                        serie.getRepsMax(), serie.getCarga(), serie.getSobraAlvo()))
                .toList();

        return new ExercicioDoTreino(exercicioTreino.getId(), exercicioTreino.getOrdem(), exercicio.getNome(),
                exercicio.getGrupoMuscular(), exercicio.isCargaPorHalter(), exercicio.isPorTempo(),
                exercicioTreino.getDescansoSegundos(),
                exercicioTreino.getObservacao(), ultimaExecucao(alunoId, exercicio), series);
    }

    /**
     * Última vez que o aluno fez o exercício (do catálogo, em qualquer treino ou rotina),
     * só com as séries de trabalho. Nulo se ele nunca fez.
     */
    private UltimaExecucao ultimaExecucao(Long alunoId, Exercicio exercicio) {
        return sessaoRepository.buscarComExercicio(alunoId, exercicio.getId(), TipoSerie.TRABALHO, Limit.of(1))
                .stream()
                .findFirst()
                .map(sessao -> resumir(sessao, exercicio))
                .orElse(null);
    }

    private static UltimaExecucao resumir(Sessao sessao, Exercicio exercicio) {
        List<SerieFeita> seriesDeTrabalho = sessao.getSeries().stream()
                .filter(serie -> serie.getPrevistoTipo() == TipoSerie.TRABALHO)
                .filter(serie -> serie.getExercicio().getId().equals(exercicio.getId()))
                .sorted(Comparator.comparingInt(SerieFeita::getPrevistoOrdem))
                .toList();

        double maiorCarga = seriesDeTrabalho.stream().mapToDouble(SerieFeita::getCarga).max().orElse(0);
        List<Integer> reps = seriesDeTrabalho.stream().map(SerieFeita::getReps).toList();
        return new UltimaExecucao(sessao.getData(), maiorCarga, reps, SugestaoDeCarga.podeSubir(seriesDeTrabalho));
    }
}
