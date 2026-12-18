package io.github.gvpoliveira.apptreino.controller;

import io.github.gvpoliveira.apptreino.dto.CorridasResponse;
import io.github.gvpoliveira.apptreino.dto.PlanoCorridaRequest;
import io.github.gvpoliveira.apptreino.dto.PlanoCorridaResponse;
import io.github.gvpoliveira.apptreino.security.UsuarioLogado;
import io.github.gvpoliveira.apptreino.service.CorridaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * A corrida dos alunos, pela professora: ver a mesma página que o aluno vê e montar o plano.
 * Fica em /api/professor/**, então o SecurityConfig já exige o perfil PROFESSOR; o service
 * confere se o aluno é dela.
 */
@RestController
@RequestMapping("/api/professor/alunos/{alunoId}")
public class CorridaProfessoraController {

    private final CorridaService corridaService;

    public CorridaProfessoraController(CorridaService corridaService) {
        this.corridaService = corridaService;
    }

    @GetMapping("/corridas")
    public CorridasResponse painel(@PathVariable Long alunoId, @AuthenticationPrincipal UsuarioLogado professora) {
        return corridaService.painelDoAluno(professora.getId(), alunoId);
    }

    /** 201 quando cria o plano; 200 quando edita o plano ativo. */
    @PutMapping("/plano-corrida")
    public ResponseEntity<PlanoCorridaResponse> salvarPlano(@PathVariable Long alunoId,
                                                            @RequestBody @Valid PlanoCorridaRequest dados,
                                                            @AuthenticationPrincipal UsuarioLogado professora) {
        CorridaService.PlanoSalvo salvo = corridaService.salvarPlano(professora.getId(), alunoId, dados);
        return ResponseEntity.status(salvo.novo() ? HttpStatus.CREATED : HttpStatus.OK).body(salvo.plano());
    }

    @DeleteMapping("/plano-corrida")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void encerrarPlano(@PathVariable Long alunoId, @AuthenticationPrincipal UsuarioLogado professora) {
        corridaService.encerrarPlano(professora.getId(), alunoId);
    }
}
