package io.github.gvpoliveira.apptreino.service;

import io.github.gvpoliveira.apptreino.dto.ExercicioCatalogoResponse;
import io.github.gvpoliveira.apptreino.dto.NovoExercicioRequest;
import io.github.gvpoliveira.apptreino.exception.RecursoNaoEncontradoException;
import io.github.gvpoliveira.apptreino.exception.RegraDeNegocioException;
import io.github.gvpoliveira.apptreino.model.Exercicio;
import io.github.gvpoliveira.apptreino.repository.ExercicioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** O catálogo de exercícios que a professora usa pra montar os treinos. */
@Service
public class CatalogoService {

    private final ExercicioRepository exercicioRepository;

    public CatalogoService(ExercicioRepository exercicioRepository) {
        this.exercicioRepository = exercicioRepository;
    }

    @Transactional(readOnly = true)
    public List<ExercicioCatalogoResponse> listar() {
        return exercicioRepository.findAllByOrderByGrupoMuscularAscNomeAsc().stream()
                .map(ExercicioCatalogoResponse::de)
                .toList();
    }

    @Transactional
    public ExercicioCatalogoResponse criar(NovoExercicioRequest dados) {
        String nome = dados.nome().strip();
        if (exercicioRepository.existsByNomeIgnoreCase(nome)) {
            throw new RegraDeNegocioException("Já existe um exercício com esse nome no catálogo.");
        }
        Exercicio exercicio = new Exercicio(nome, dados.grupoMuscular().strip(), dados.cargaPorHalter(),
                dados.porTempo());
        return ExercicioCatalogoResponse.de(exercicioRepository.save(exercicio));
    }

    /**
     * Corrige um exercício do catálogo (nome, grupo, "por halter", "por tempo"). O catálogo é um só
     * pra todas as professoras, e a mudança vale também pros treinos já registrados com ele.
     */
    @Transactional
    public ExercicioCatalogoResponse editar(Long id, NovoExercicioRequest dados) {
        Exercicio exercicio = exercicioRepository.findById(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Exercício não encontrado."));
        String nome = dados.nome().strip();
        if (exercicioRepository.existsByNomeIgnoreCaseAndIdNot(nome, id)) {
            throw new RegraDeNegocioException("Já existe um exercício com esse nome no catálogo.");
        }
        exercicio.editar(nome, dados.grupoMuscular().strip(), dados.cargaPorHalter(), dados.porTempo());
        return ExercicioCatalogoResponse.de(exercicio);
    }
}
