package io.github.gvpoliveira.apptreino.service;

import io.github.gvpoliveira.apptreino.dto.AlunoRef;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse;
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

    private EstatisticasResponse calcular(Usuario aluno, Periodo periodo) {
        Integer meta = rotinaRepository.findByAlunoIdAndAtivaTrue(aluno.getId())
                .map(Rotina::metaSemanal)
                .orElse(null);
        // Dentro da transação: as dores e os cardios de cada sessão ainda podem ser carregados
        return CalculoDeEstatisticas.calcular(new AlunoRef(aluno.getId(), aluno.getNome()),
                sessaoRepository.buscarComSeries(aluno.getId()), meta, periodo, LocalDate.now(clock));
    }
}
