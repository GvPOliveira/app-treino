package io.github.gvpoliveira.apptreino.service;

import io.github.gvpoliveira.apptreino.dto.MedidaRequest;
import io.github.gvpoliveira.apptreino.dto.MedidaResponse;
import io.github.gvpoliveira.apptreino.exception.RecursoNaoEncontradoException;
import io.github.gvpoliveira.apptreino.exception.RegraDeNegocioException;
import io.github.gvpoliveira.apptreino.model.MedidaCorporal;
import io.github.gvpoliveira.apptreino.repository.MedidaCorporalRepository;
import io.github.gvpoliveira.apptreino.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Peso e medidas do corpo: o aluno registra, corrige e exclui as próprias medições. */
@Service
public class MedidaService {

    private final MedidaCorporalRepository medidaRepository;
    private final UsuarioRepository usuarioRepository;
    private final Clock clock;

    public MedidaService(MedidaCorporalRepository medidaRepository, UsuarioRepository usuarioRepository, Clock clock) {
        this.medidaRepository = medidaRepository;
        this.usuarioRepository = usuarioRepository;
        this.clock = clock;
    }

    /**
     * Todas as medições, da mais nova pra mais antiga. Sem paginação de propósito: pesando toda
     * semana, são umas 50 por ano, e o gráfico precisa de todas de uma vez.
     */
    @Transactional(readOnly = true)
    public List<MedidaResponse> listar(Long alunoId) {
        return medidaRepository.findByAlunoIdOrderByDataDesc(alunoId).stream().map(MedidaResponse::de).toList();
    }

    /** O resultado do PUT: a medição gravada e se ela é nova (201) ou substituiu uma do mesmo dia (200). */
    public record Registro(MedidaResponse medida, boolean nova) {
    }

    /**
     * Cria a medição do dia ou substitui a que já existe. Por isso é PUT, e não POST: o endereço
     * (/medidas/2026-12-15) identifica a medição, e mandar o mesmo pedido duas vezes dá o mesmo
     * resultado (idempotente).
     */
    @Transactional
    public Registro registrar(Long alunoId, LocalDate data, MedidaRequest dados) {
        if (data.isAfter(LocalDate.now(clock))) {
            throw new RegraDeNegocioException("A data da medida não pode ser no futuro.");
        }
        Optional<MedidaCorporal> existente = medidaRepository.findByAlunoIdAndData(alunoId, data);
        if (existente.isPresent()) {
            // Veio do banco nesta transação: o Hibernate grava a mudança no fim, sem save()
            existente.get().registrar(dados.medidas());
            return new Registro(MedidaResponse.de(existente.get()), false);
        }
        MedidaCorporal nova = medidaRepository.save(
                new MedidaCorporal(usuarioRepository.getReferenceById(alunoId), data, dados.medidas()));
        return new Registro(MedidaResponse.de(nova), true);
    }

    @Transactional
    public void excluir(Long alunoId, LocalDate data) {
        MedidaCorporal medida = medidaRepository.findByAlunoIdAndData(alunoId, data)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Medida não encontrada."));
        medidaRepository.delete(medida);
    }
}
