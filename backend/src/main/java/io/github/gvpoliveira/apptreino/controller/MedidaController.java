package io.github.gvpoliveira.apptreino.controller;

import io.github.gvpoliveira.apptreino.dto.MedidaRequest;
import io.github.gvpoliveira.apptreino.dto.MedidaResponse;
import io.github.gvpoliveira.apptreino.security.UsuarioLogado;
import io.github.gvpoliveira.apptreino.service.MedidaService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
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

import java.time.LocalDate;
import java.util.List;

/**
 * Peso e medidas do aluno logado. Fica em /api/aluno/**, então o SecurityConfig já exige o
 * perfil ALUNO; cada consulta filtra pelo id de quem está logado, e um aluno não vê o do outro.
 * A professora mexe nas mesmas medições pelas rotas dela, em ProfessoraController.
 */
@RestController
@RequestMapping("/api/aluno/medidas")
public class MedidaController {

    private final MedidaService medidaService;

    public MedidaController(MedidaService medidaService) {
        this.medidaService = medidaService;
    }

    @GetMapping
    public List<MedidaResponse> listar(@AuthenticationPrincipal UsuarioLogado aluno) {
        return medidaService.listar(aluno.getId());
    }

    /** 201 quando cria a medição do dia; 200 quando substitui a que já existia. */
    @PutMapping("/{data}")
    public ResponseEntity<MedidaResponse> registrar(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
                                                    @RequestBody @Valid MedidaRequest dados,
                                                    @AuthenticationPrincipal UsuarioLogado aluno) {
        MedidaService.Registro registro = medidaService.registrar(aluno.getId(), data, dados);
        return ResponseEntity.status(registro.nova() ? HttpStatus.CREATED : HttpStatus.OK).body(registro.medida());
    }

    @DeleteMapping("/{data}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
                        @AuthenticationPrincipal UsuarioLogado aluno) {
        medidaService.excluir(aluno.getId(), data);
    }
}
