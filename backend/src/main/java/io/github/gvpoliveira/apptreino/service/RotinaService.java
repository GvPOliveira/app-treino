package io.github.gvpoliveira.apptreino.service;

import io.github.gvpoliveira.apptreino.dto.AlunoRef;
import io.github.gvpoliveira.apptreino.dto.RotinaRequest;
import io.github.gvpoliveira.apptreino.dto.RotinaResponse;
import io.github.gvpoliveira.apptreino.dto.RotinaResponse.TreinoDaRotina;
import io.github.gvpoliveira.apptreino.exception.RecursoNaoEncontradoException;
import io.github.gvpoliveira.apptreino.exception.RegraDeNegocioException;
import io.github.gvpoliveira.apptreino.model.Rotina;
import io.github.gvpoliveira.apptreino.model.Treino;
import io.github.gvpoliveira.apptreino.model.Usuario;
import io.github.gvpoliveira.apptreino.model.enums.TipoDivisao;
import io.github.gvpoliveira.apptreino.repository.RotinaRepository;
import io.github.gvpoliveira.apptreino.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** A professora cria, vê e edita as rotinas dos alunos dela. */
@Service
public class RotinaService {

    private final RotinaRepository rotinaRepository;
    private final UsuarioRepository usuarioRepository;
    private final SituacaoDoAluno situacao;
    private final Clock clock;

    public RotinaService(RotinaRepository rotinaRepository, UsuarioRepository usuarioRepository,
                         SituacaoDoAluno situacao, Clock clock) {
        this.rotinaRepository = rotinaRepository;
        this.usuarioRepository = usuarioRepository;
        this.situacao = situacao;
        this.clock = clock;
    }

    /**
     * Cria a rotina já ativa. A rotina ativa anterior sai do ar (o aluno tem uma só por vez),
     * mas os treinos que ele registrou nela continuam no histórico.
     */
    @Transactional
    public Long criar(Long professoraId, Long alunoId, RotinaRequest dados) {
        Usuario aluno = usuarioRepository.findByIdAndProfessorId(alunoId, professoraId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Aluno não encontrado."));

        rotinaRepository.findByAlunoIdAndAtivaTrue(alunoId).ifPresent(antiga -> {
            antiga.desativar();
            // Grava já: no fim da transação o Hibernate faria o insert da nova antes do update
            // da antiga, e o banco recusaria duas rotinas ativas pro mesmo aluno
            rotinaRepository.flush();
        });

        Rotina rotina = new Rotina(aluno, aluno.getProfessor(), dados.nome().strip(), dados.objetivo(),
                dados.dificuldade(), dados.tipoDivisao(), metaInformadaOuPadrao(dados),
                Textos.ouNulo(dados.orientacoes()), LocalDate.now(clock));
        return rotinaRepository.save(rotina).getId();
    }

    @Transactional(readOnly = true)
    public RotinaResponse buscar(Long professoraId, Long rotinaId) {
        Rotina rotina = rotinaDaProfessora(professoraId, rotinaId);
        Long alunoId = rotina.getAluno().getId();
        Map<Long, LocalDate> ultimaData = situacao.ultimaDataPorTreino(alunoId, rotina);
        // O "próximo" só faz sentido na rotina que o aluno está seguindo
        Optional<Treino> proximo = rotina.isAtiva()
                ? situacao.proximoTreino(alunoId, rotina, LocalDate.now(clock))
                : Optional.empty();

        List<TreinoDaRotina> treinos = rotina.getTreinos().stream()
                .map(treino -> new TreinoDaRotina(treino.getId(), treino.getLetra(), treino.getNome(),
                        treino.getDiaSemana(), treino.totalExercicios(), treino.totalSeries(),
                        ultimaData.get(treino.getId()), proximo.map(treino::equals).orElse(false)))
                .toList();

        return new RotinaResponse(rotina.getId(), rotina.getNome(), rotina.getObjetivo(), rotina.getDificuldade(),
                rotina.getTipoDivisao(), rotina.getTreinosPorSemana(), rotina.metaSemanal(), rotina.getOrientacoes(),
                rotina.isAtiva(), rotina.getDataInicio(),
                new AlunoRef(alunoId, rotina.getAluno().getNome()), treinos);
    }

    @Transactional
    public void editar(Long professoraId, Long rotinaId, RotinaRequest dados) {
        Rotina rotina = rotinaDaProfessora(professoraId, rotinaId);
        if (dados.tipoDivisao() != rotina.getTipoDivisao()) {
            // Trocar a divisão mudaria o sentido dos treinos (dias fixos x sequência)
            throw new RegraDeNegocioException(
                    "A divisão de uma rotina não muda depois de criada. Pra trocar, crie uma rotina nova.");
        }
        rotina.editar(dados.nome().strip(), dados.objetivo(), dados.dificuldade(), metaInformadaOuPadrao(dados),
                Textos.ouNulo(dados.orientacoes()));
    }

    Rotina rotinaDaProfessora(Long professoraId, Long rotinaId) {
        return rotinaRepository.buscarDaProfessora(rotinaId, professoraId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Rotina não encontrada."));
    }

    /**
     * Em sequência, a meta é obrigatória (o DTO confere). Por dia da semana, a meta vem dos
     * dias com treino; o banco ainda pede um número, então guarda o informado ou 1.
     */
    private static int metaInformadaOuPadrao(RotinaRequest dados) {
        if (dados.treinosPorSemana() != null) {
            return dados.treinosPorSemana();
        }
        return dados.tipoDivisao() == TipoDivisao.SEQUENCIA ? 3 : 1;
    }
}
