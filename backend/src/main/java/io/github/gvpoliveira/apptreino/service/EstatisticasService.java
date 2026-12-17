package io.github.gvpoliveira.apptreino.service;

import io.github.gvpoliveira.apptreino.dto.AlunoRef;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse;
import io.github.gvpoliveira.apptreino.dto.EvolucaoDoExercicioResponse;
import io.github.gvpoliveira.apptreino.dto.Periodo;
import io.github.gvpoliveira.apptreino.exception.RecursoNaoEncontradoException;
import io.github.gvpoliveira.apptreino.model.Rotina;
import io.github.gvpoliveira.apptreino.model.Usuario;
import io.github.gvpoliveira.apptreino.repository.RotinaRepository;
import io.github.gvpoliveira.apptreino.repository.SessaoRepository;
import io.github.gvpoliveira.apptreino.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;

/**
 * Busca os treinos do aluno e entrega pro CalculoDeEstatisticas, que faz as contas.
 * O aluno vê as próprias estatísticas; a professora, as dos alunos dela (outro aluno responde 404).
 *
 * A evolução de um exercício só sai das mesmas contas: calcula tudo e pega o exercício pedido.
 * Faz mais conta que o necessário, mas as regras (melhor série, situação, recorde) ficam num lugar só,
 * e a tela do exercício nunca discorda da lista. Com o histórico de um aluno, a conta é rápida.
 */
@Service
public class EstatisticasService {

    private final UsuarioRepository usuarioRepository;
    private final RotinaRepository rotinaRepository;
    private final SessaoRepository sessaoRepository;
    private final Clock clock;

    public EstatisticasService(UsuarioRepository usuarioRepository, RotinaRepository rotinaRepository,
                               SessaoRepository sessaoRepository, Clock clock) {
        this.usuarioRepository = usuarioRepository;
        this.rotinaRepository = rotinaRepository;
        this.sessaoRepository = sessaoRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public EstatisticasResponse doAluno(Long alunoId, Periodo periodo) {
        Usuario aluno = usuarioRepository.findById(alunoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Aluno não encontrado."));
        return calcular(aluno, periodo);
    }

    @Transactional(readOnly = true)
    public EstatisticasResponse daProfessora(Long professoraId, Long alunoId, Periodo periodo) {
        Usuario aluno = usuarioRepository.findByIdAndProfessorId(alunoId, professoraId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Aluno não encontrado."));
        return calcular(aluno, periodo);
    }

    @Transactional(readOnly = true)
    public EvolucaoDoExercicioResponse exercicioDoAluno(Long alunoId, Long exercicioId, Periodo periodo) {
        return doExercicio(doAluno(alunoId, periodo), exercicioId);
    }

    @Transactional(readOnly = true)
    public EvolucaoDoExercicioResponse exercicioDaProfessora(Long professoraId, Long alunoId, Long exercicioId,
                                                             Periodo periodo) {
        return doExercicio(daProfessora(professoraId, alunoId, periodo), exercicioId);
    }

    /** Exercício que não foi feito no período (ou que não existe) responde 404. */
    private static EvolucaoDoExercicioResponse doExercicio(EstatisticasResponse estatisticas, Long exercicioId) {
        EstatisticasResponse.EvolucaoExercicio exercicio = estatisticas.exercicios().stream()
                .filter(e -> e.id().equals(exercicioId))
                .findFirst()
                .orElseThrow(() -> new RecursoNaoEncontradoException("Esse exercício não foi feito no período."));
        return new EvolucaoDoExercicioResponse(estatisticas.aluno(), estatisticas.periodo(), estatisticas.inicio(),
                estatisticas.fim(), exercicio);
    }

    private EstatisticasResponse calcular(Usuario aluno, Periodo periodo) {
        Integer meta = rotinaRepository.findByAlunoIdAndAtivaTrue(aluno.getId())
                .map(Rotina::metaSemanal)
                .orElse(null);
        // Dentro da transação: as dores e os cardios de cada sessão ainda podem ser carregados
        return CalculoDeEstatisticas.calcular(new AlunoRef(aluno.getId(), aluno.getNome()),
                sessaoRepository.buscarComSeries(aluno.getId()), meta, periodo, LocalDate.now(clock));
    }
}
