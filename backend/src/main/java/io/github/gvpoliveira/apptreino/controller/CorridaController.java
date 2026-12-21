package io.github.gvpoliveira.apptreino.controller;

import io.github.gvpoliveira.apptreino.dto.CorridaRequest;
import io.github.gvpoliveira.apptreino.dto.CorridaResponse;
import io.github.gvpoliveira.apptreino.dto.CorridasDeHojeResponse;
import io.github.gvpoliveira.apptreino.dto.CorridasResponse;
import io.github.gvpoliveira.apptreino.security.UsuarioLogado;
import io.github.gvpoliveira.apptreino.service.CorridaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * As corridas do aluno logado. Fica em /api/aluno/**, então o SecurityConfig já exige o perfil
 * ALUNO, e cada operação filtra pelo id de quem está logado.
 */
@RestController
@RequestMapping("/api/aluno/corridas")
public class CorridaController {

    private final CorridaService corridaService;

    public CorridaController(CorridaService corridaService) {
        this.corridaService = corridaService;
    }

    /** O plano ativo, o resumo por semana, os alertas e as corridas feitas. */
    @GetMapping
    public CorridasResponse painel(@AuthenticationPrincipal UsuarioLogado aluno) {
        return corridaService.painel(aluno.getId());
    }

    /** As corridas do plano marcadas pra hoje: o aviso "Hoje tem corrida" do início. */
    @GetMapping("/hoje")
    public CorridasDeHojeResponse hoje(@AuthenticationPrincipal UsuarioLogado aluno) {
        return corridaService.corridasDeHoje(aluno.getId());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CorridaResponse registrar(@RequestBody @Valid CorridaRequest dados,
                                     @AuthenticationPrincipal UsuarioLogado aluno) {
        return corridaService.registrar(aluno.getId(), dados);
    }

    @PutMapping("/{id}")
    public CorridaResponse corrigir(@PathVariable Long id, @RequestBody @Valid CorridaRequest dados,
                                    @AuthenticationPrincipal UsuarioLogado aluno) {
        return corridaService.corrigir(aluno.getId(), id, dados);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable Long id, @AuthenticationPrincipal UsuarioLogado aluno) {
        corridaService.excluir(aluno.getId(), id);
    }
}
