package io.github.gvpoliveira.apptreino.controller;

import io.github.gvpoliveira.apptreino.dto.AlunoDaListaResponse;
import io.github.gvpoliveira.apptreino.dto.AnotacoesRequest;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse;
import io.github.gvpoliveira.apptreino.dto.EvolucaoDoExercicioResponse;
import io.github.gvpoliveira.apptreino.dto.ExercicioCatalogoResponse;
import io.github.gvpoliveira.apptreino.dto.FichaAlunoResponse;
import io.github.gvpoliveira.apptreino.dto.IdResponse;
import io.github.gvpoliveira.apptreino.dto.InicioProfessoraResponse;
import io.github.gvpoliveira.apptreino.dto.MedidaRequest;
import io.github.gvpoliveira.apptreino.dto.MedidaResponse;
import io.github.gvpoliveira.apptreino.dto.NovoExercicioRequest;
import io.github.gvpoliveira.apptreino.dto.Periodo;
import io.github.gvpoliveira.apptreino.dto.RotinaRequest;
import io.github.gvpoliveira.apptreino.dto.RotinaResponse;
import io.github.gvpoliveira.apptreino.dto.TreinoEdicaoResponse;
import io.github.gvpoliveira.apptreino.dto.TreinoRequest;
import io.github.gvpoliveira.apptreino.security.UsuarioLogado;
import io.github.gvpoliveira.apptreino.service.AcompanhamentoService;
import io.github.gvpoliveira.apptreino.service.CatalogoService;
import io.github.gvpoliveira.apptreino.service.CorridaService;
import io.github.gvpoliveira.apptreino.service.EstatisticasService;
import io.github.gvpoliveira.apptreino.service.MedidaService;
import io.github.gvpoliveira.apptreino.service.RelatorioDeEvolucao;
import io.github.gvpoliveira.apptreino.service.RotinaService;
import io.github.gvpoliveira.apptreino.service.TreinoService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

/**
 * Rotas da professora. O SecurityConfig só deixa entrar aqui quem tem o perfil PROFESSOR;
 * os services ainda conferem, em cada busca, se o aluno é dela.
 * <p>
 * O controller só recebe, valida (@Valid) e devolve. As regras ficam nos services.
 */
@RestController
@RequestMapping("/api/professor")
public class ProfessoraController {

    private final AcompanhamentoService acompanhamento;
    private final RotinaService rotinaService;
    private final TreinoService treinoService;
    private final CatalogoService catalogoService;
    private final EstatisticasService estatisticasService;
    private final RelatorioDeEvolucao relatorio;
    private final MedidaService medidaService;
    private final CorridaService corridaService;

    public ProfessoraController(AcompanhamentoService acompanhamento, RotinaService rotinaService,
                                TreinoService treinoService, CatalogoService catalogoService,
                                EstatisticasService estatisticasService, RelatorioDeEvolucao relatorio,
                                MedidaService medidaService, CorridaService corridaService) {
        this.acompanhamento = acompanhamento;
        this.rotinaService = rotinaService;
        this.treinoService = treinoService;
        this.catalogoService = catalogoService;
        this.estatisticasService = estatisticasService;
        this.relatorio = relatorio;
        this.medidaService = medidaService;
        this.corridaService = corridaService;
    }

    // ---------- Alunos ----------

    @GetMapping("/inicio")
    public InicioProfessoraResponse inicio(@AuthenticationPrincipal UsuarioLogado professora) {
        return acompanhamento.inicio(professora.getId());
    }

    @GetMapping("/alunos")
    public List<AlunoDaListaResponse> alunos(@AuthenticationPrincipal UsuarioLogado professora) {
        return acompanhamento.alunos(professora.getId());
    }

    @GetMapping("/alunos/{id}")
    public FichaAlunoResponse ficha(@PathVariable Long id, @AuthenticationPrincipal UsuarioLogado professora) {
        return acompanhamento.ficha(professora.getId(), id);
    }

    @PutMapping("/alunos/{id}/anotacoes")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void anotar(@PathVariable Long id, @RequestBody @Valid AnotacoesRequest dados,
                       @AuthenticationPrincipal UsuarioLogado professora) {
        acompanhamento.anotar(professora.getId(), id, dados.anotacoes());
    }

    @GetMapping("/alunos/{id}/estatisticas")
    public EstatisticasResponse estatisticas(@PathVariable Long id,
                                             @RequestParam(defaultValue = "MESES_3") Periodo periodo,
                                             @AuthenticationPrincipal UsuarioLogado professora) {
        return estatisticasService.daProfessora(professora.getId(), id, periodo);
    }

    @GetMapping("/alunos/{id}/estatisticas/exercicios/{exercicioId}")
    public EvolucaoDoExercicioResponse evolucaoDoExercicio(@PathVariable Long id, @PathVariable Long exercicioId,
                                                           @RequestParam(defaultValue = "MESES_3") Periodo periodo,
                                                           @AuthenticationPrincipal UsuarioLogado professora) {
        return estatisticasService.exercicioDaProfessora(professora.getId(), id, exercicioId, periodo);
    }

    @GetMapping("/alunos/{id}/estatisticas/pdf")
    public ResponseEntity<byte[]> estatisticasPdf(@PathVariable Long id,
                                                  @RequestParam(defaultValue = "MESES_3") Periodo periodo,
                                                  @AuthenticationPrincipal UsuarioLogado professora) {
        EstatisticasResponse dados = estatisticasService.daProfessora(professora.getId(), id, periodo);
        return RespostaPdf.evolucao(dados, relatorio.gerar(dados,
                corridaService.painelDoAluno(professora.getId(), id), medidaService.listarDoAluno(professora.getId(), id)));
    }

    // ---------- Peso e medidas do aluno (as mesmas do /api/aluno/medidas) ----------

    @GetMapping("/alunos/{id}/medidas")
    public List<MedidaResponse> medidas(@PathVariable Long id, @AuthenticationPrincipal UsuarioLogado professora) {
        return medidaService.listarDoAluno(professora.getId(), id);
    }

    /** 201 quando cria a medição do dia; 200 quando substitui a que já existia. */
    @PutMapping("/alunos/{id}/medidas/{data}")
    public ResponseEntity<MedidaResponse> registrarMedida(@PathVariable Long id,
                                                          @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
                                                          @RequestBody @Valid MedidaRequest dados,
                                                          @AuthenticationPrincipal UsuarioLogado professora) {
        MedidaService.Registro registro = medidaService.registrarParaOAluno(professora.getId(), id, data, dados);
        return ResponseEntity.status(registro.nova() ? HttpStatus.CREATED : HttpStatus.OK).body(registro.medida());
    }

    @DeleteMapping("/alunos/{id}/medidas/{data}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluirMedida(@PathVariable Long id,
                              @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
                              @AuthenticationPrincipal UsuarioLogado professora) {
        medidaService.excluirDoAluno(professora.getId(), id, data);
    }

    // ---------- Rotinas ----------

    @PostMapping("/alunos/{id}/rotinas")
    @ResponseStatus(HttpStatus.CREATED)
    public IdResponse criarRotina(@PathVariable Long id, @RequestBody @Valid RotinaRequest dados,
                                  @AuthenticationPrincipal UsuarioLogado professora) {
        return new IdResponse(rotinaService.criar(professora.getId(), id, dados));
    }

    @GetMapping("/rotinas/{id}")
    public RotinaResponse rotina(@PathVariable Long id, @AuthenticationPrincipal UsuarioLogado professora) {
        return rotinaService.buscar(professora.getId(), id);
    }

    @PutMapping("/rotinas/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void editarRotina(@PathVariable Long id, @RequestBody @Valid RotinaRequest dados,
                             @AuthenticationPrincipal UsuarioLogado professora) {
        rotinaService.editar(professora.getId(), id, dados);
    }

    // ---------- Treinos ----------

    @PostMapping("/rotinas/{id}/treinos")
    @ResponseStatus(HttpStatus.CREATED)
    public IdResponse criarTreino(@PathVariable Long id, @RequestBody @Valid TreinoRequest dados,
                                  @AuthenticationPrincipal UsuarioLogado professora) {
        return new IdResponse(treinoService.criar(professora.getId(), id, dados));
    }

    @GetMapping("/treinos/{id}")
    public TreinoEdicaoResponse treino(@PathVariable Long id, @AuthenticationPrincipal UsuarioLogado professora) {
        return treinoService.buscar(professora.getId(), id);
    }

    @PutMapping("/treinos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void editarTreino(@PathVariable Long id, @RequestBody @Valid TreinoRequest dados,
                             @AuthenticationPrincipal UsuarioLogado professora) {
        treinoService.editar(professora.getId(), id, dados);
    }

    @DeleteMapping("/treinos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removerTreino(@PathVariable Long id, @AuthenticationPrincipal UsuarioLogado professora) {
        treinoService.remover(professora.getId(), id);
    }

    // ---------- Catálogo ----------

    @GetMapping("/exercicios")
    public List<ExercicioCatalogoResponse> catalogo() {
        return catalogoService.listar();
    }

    @PostMapping("/exercicios")
    @ResponseStatus(HttpStatus.CREATED)
    public ExercicioCatalogoResponse criarExercicio(@RequestBody @Valid NovoExercicioRequest dados) {
        return catalogoService.criar(dados);
    }

    @PutMapping("/exercicios/{id}")
    public ExercicioCatalogoResponse editarExercicio(@PathVariable Long id,
                                                     @RequestBody @Valid NovoExercicioRequest dados) {
        return catalogoService.editar(id, dados);
    }
}
