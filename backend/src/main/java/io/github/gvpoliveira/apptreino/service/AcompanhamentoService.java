package io.github.gvpoliveira.apptreino.service;

import io.github.gvpoliveira.apptreino.dto.AlunoDaListaResponse;
import io.github.gvpoliveira.apptreino.dto.AlunoRef;
import io.github.gvpoliveira.apptreino.dto.FichaAlunoResponse;
import io.github.gvpoliveira.apptreino.dto.FichaAlunoResponse.RotinaAtual;
import io.github.gvpoliveira.apptreino.dto.FichaAlunoResponse.TreinoRef;
import io.github.gvpoliveira.apptreino.dto.InicioProfessoraResponse;
import io.github.gvpoliveira.apptreino.dto.ResumoSessao;
import io.github.gvpoliveira.apptreino.dto.ResumoSessao.CardioFeito;
import io.github.gvpoliveira.apptreino.dto.ResumoSessao.Dor;
import io.github.gvpoliveira.apptreino.exception.RecursoNaoEncontradoException;
import io.github.gvpoliveira.apptreino.model.Rotina;
import io.github.gvpoliveira.apptreino.model.Sessao;
import io.github.gvpoliveira.apptreino.model.Treino;
import io.github.gvpoliveira.apptreino.model.Usuario;
import io.github.gvpoliveira.apptreino.repository.RotinaRepository;
import io.github.gvpoliveira.apptreino.repository.SessaoRepository;
import io.github.gvpoliveira.apptreino.repository.UltimaDataDoAluno;
import io.github.gvpoliveira.apptreino.repository.UsuarioRepository;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * O que a professora acompanha dos alunos dela: início, lista, ficha e anotações.
 * <p>
 * Toda busca filtra pela professora logada. Aluno de outra professora responde 404,
 * como se não existisse: assim nem dá pra descobrir quais ids existem.
 */
@Service
public class AcompanhamentoService {

    /** Quantos treinos recentes aparecem no início da professora. */
    static final int TREINOS_NO_INICIO = 10;

    private final UsuarioRepository usuarioRepository;
    private final RotinaRepository rotinaRepository;
    private final SessaoRepository sessaoRepository;
    private final SituacaoDoAluno situacao;
    private final Clock clock;

    public AcompanhamentoService(UsuarioRepository usuarioRepository, RotinaRepository rotinaRepository,
                                 SessaoRepository sessaoRepository, SituacaoDoAluno situacao, Clock clock) {
        this.usuarioRepository = usuarioRepository;
        this.rotinaRepository = rotinaRepository;
        this.sessaoRepository = sessaoRepository;
        this.situacao = situacao;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public InicioProfessoraResponse inicio(Long professoraId) {
        int totalAlunos = usuarioRepository.findByProfessorIdOrderByNomeAsc(professoraId).size();
        List<ResumoSessao> ultimos = sessaoRepository
                .buscarUltimasDosAlunos(professoraId, Limit.of(TREINOS_NO_INICIO)).stream()
                .map(AcompanhamentoService::resumo)
                .toList();
        return new InicioProfessoraResponse(totalAlunos, ultimos);
    }

    @Transactional(readOnly = true)
    public List<AlunoDaListaResponse> alunos(Long professoraId) {
        // Duas consultas pra lista toda, em vez de duas por aluno
        Map<Long, String> rotinaPorAluno = rotinaRepository.findByAlunoProfessorIdAndAtivaTrue(professoraId).stream()
                .collect(Collectors.toMap(rotina -> rotina.getAluno().getId(), Rotina::getNome));
        Map<Long, LocalDate> ultimoTreinoPorAluno = sessaoRepository.buscarUltimaDataPorAluno(professoraId).stream()
                .collect(Collectors.toMap(UltimaDataDoAluno::alunoId, UltimaDataDoAluno::data));

        return usuarioRepository.findByProfessorIdOrderByNomeAsc(professoraId).stream()
                .map(aluno -> new AlunoDaListaResponse(aluno.getId(), aluno.getNome(),
                        rotinaPorAluno.get(aluno.getId()), ultimoTreinoPorAluno.get(aluno.getId())))
                .toList();
    }

    @Transactional(readOnly = true)
    public FichaAlunoResponse ficha(Long professoraId, Long alunoId) {
        Usuario aluno = alunoDaProfessora(professoraId, alunoId);
        Optional<Rotina> rotina = rotinaRepository.findByAlunoIdAndAtivaTrue(alunoId);
        LocalDate hoje = LocalDate.now(clock);

        return new FichaAlunoResponse(
                aluno.getId(),
                aluno.getNome(),
                aluno.getAnotacoes(),
                rotina.map(r -> rotinaAtual(alunoId, r, hoje)).orElse(null),
                rotina.map(r -> situacao.semana(alunoId, r, hoje)).orElse(null),
                sessaoRepository.findFirstByAlunoIdOrderByDataDescIdDesc(alunoId)
                        .map(AcompanhamentoService::resumo)
                        .orElse(null));
    }

    @Transactional
    public void anotar(Long professoraId, Long alunoId, String anotacoes) {
        // Sem save(): o aluno veio do banco nesta transação, e o Hibernate grava a mudança no fim
        alunoDaProfessora(professoraId, alunoId).anotar(Textos.ouNulo(anotacoes));
    }

    private Usuario alunoDaProfessora(Long professoraId, Long alunoId) {
        return usuarioRepository.findByIdAndProfessorId(alunoId, professoraId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Aluno não encontrado."));
    }

    private RotinaAtual rotinaAtual(Long alunoId, Rotina rotina, LocalDate hoje) {
        TreinoRef proximo = situacao.proximoTreino(alunoId, rotina, hoje)
                .map(treino -> new TreinoRef(treino.getLetra(), treino.getNome()))
                .orElse(null);
        List<String> letras = rotina.getTreinos().stream().map(Treino::getLetra).toList();
        return new RotinaAtual(rotina.getId(), rotina.getNome(), rotina.getObjetivo(), rotina.getDificuldade(),
                rotina.getTipoDivisao(), rotina.metaSemanal(), letras, proximo);
    }

    static ResumoSessao resumo(Sessao sessao) {
        Treino treino = sessao.getTreino();
        Usuario aluno = sessao.getAluno();
        Dor dor = sessao.getDorNivel() == null ? null
                : new Dor(sessao.getDorNivel(), sessao.getDorLocais(), sessao.getDorOutroLocal());
        List<CardioFeito> cardios = sessao.getCardios().stream()
                .map(c -> new CardioFeito(c.getTipo(), c.getMinutos(), c.getVelocidadeKmh(), c.getInclinacao(),
                        c.getNivel(), c.getDistanciaKm()))
                .toList();
        return new ResumoSessao(sessao.getId(), new AlunoRef(aluno.getId(), aluno.getNome()), treino.getLetra(),
                treino.getNome(), sessao.getData(), sessao.getRegistradaEm(), sessao.getObservacao(), dor, cardios,
                ProgressaoDeCarga.doTreino(sessao.getSeries()));
    }
}
