package io.github.gvpoliveira.apptreino.controller;

import io.github.gvpoliveira.apptreino.dto.CorrecaoSessaoRequest;
import io.github.gvpoliveira.apptreino.dto.EstatisticasResponse;
import io.github.gvpoliveira.apptreino.dto.EvolucaoDoExercicioResponse;
import io.github.gvpoliveira.apptreino.dto.HistoricoResponse;
import io.github.gvpoliveira.apptreino.dto.ExecucaoTreinoResponse;
import io.github.gvpoliveira.apptreino.dto.IdResponse;
import io.github.gvpoliveira.apptreino.dto.InicioAlunoResponse;
import io.github.gvpoliveira.apptreino.dto.NovaSessaoRequest;
import io.github.gvpoliveira.apptreino.dto.Periodo;
import io.github.gvpoliveira.apptreino.dto.SessaoDetalheResponse;
import io.github.gvpoliveira.apptreino.security.UsuarioLogado;
import io.github.gvpoliveira.apptreino.service.CorridaService;
import io.github.gvpoliveira.apptreino.service.EstatisticasService;
import io.github.gvpoliveira.apptreino.service.ExecucaoTreinoService;
import io.github.gvpoliveira.apptreino.service.HistoricoService;
import io.github.gvpoliveira.apptreino.service.InicioAlunoService;
import io.github.gvpoliveira.apptreino.service.MedidaService;
import io.github.gvpoliveira.apptreino.service.RelatorioDeEvolucao;
import io.github.gvpoliveira.apptreino.service.SessaoService;
import jakarta.validation.Valid;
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

/**
 * Rotas do aluno. Só quem tem o perfil ALUNO chega aqui (ver SecurityConfig).
 * <p>
 * O controller só recebe e devolve: as regras ficam nos services. O id do aluno
 * vem sempre do usuário logado, nunca da URL ou do corpo.
 */
@RestController
@RequestMapping("/api/aluno")
public class AlunoController {

    private final InicioAlunoService inicioAlunoService;
    private final ExecucaoTreinoService execucaoTreinoService;
    private final SessaoService sessaoService;
    private final EstatisticasService estatisticasService;
    private final RelatorioDeEvolucao relatorio;
    private final HistoricoService historicoService;
    private final CorridaService corridaService;
    private final MedidaService medidaService;

    public AlunoController(InicioAlunoService inicioAlunoService, ExecucaoTreinoService execucaoTreinoService,
                           SessaoService sessaoService, EstatisticasService estatisticasService,
                           RelatorioDeEvolucao relatorio, HistoricoService historicoService,
                           CorridaService corridaService, MedidaService medidaService) {
        this.inicioAlunoService = inicioAlunoService;
        this.execucaoTreinoService = execucaoTreinoService;
        this.sessaoService = sessaoService;
        this.estatisticasService = estatisticasService;
        this.relatorio = relatorio;
        this.historicoService = historicoService;
        this.corridaService = corridaService;
        this.medidaService = medidaService;
    }

    @GetMapping("/inicio")
    public InicioAlunoResponse inicio(@AuthenticationPrincipal UsuarioLogado aluno) {
        return inicioAlunoService.montar(aluno.getId());
    }

    @GetMapping("/treinos/{id}/execucao")
    public ExecucaoTreinoResponse execucao(@PathVariable Long id, @AuthenticationPrincipal UsuarioLogado aluno) {
        return execucaoTreinoService.montar(aluno.getId(), id);
    }

    /** 201 quando grava o treino; 200 quando ele já tinha sido gravado (mesmo idCliente enviado de novo). */
    @PostMapping("/sessoes")
    public ResponseEntity<IdResponse> registrarSessao(@RequestBody @Valid NovaSessaoRequest dados,
                                                      @AuthenticationPrincipal UsuarioLogado aluno) {
        SessaoService.Registro registro = sessaoService.registrar(aluno.getId(), dados);
        return ResponseEntity.status(registro.nova() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(new IdResponse(registro.id()));
    }

    // ---------- Histórico ----------

    @GetMapping("/sessoes")
    public HistoricoResponse historico(@RequestParam(defaultValue = "0") int pagina,
                                       @AuthenticationPrincipal UsuarioLogado aluno) {
        return historicoService.listar(aluno.getId(), pagina);
    }

    @GetMapping("/sessoes/{id}")
    public SessaoDetalheResponse sessao(@PathVariable Long id, @AuthenticationPrincipal UsuarioLogado aluno) {
        return historicoService.detalhe(aluno.getId(), id);
    }

    @PutMapping("/sessoes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void corrigirSessao(@PathVariable Long id, @RequestBody @Valid CorrecaoSessaoRequest dados,
                               @AuthenticationPrincipal UsuarioLogado aluno) {
        historicoService.corrigir(aluno.getId(), id, dados);
    }

    @DeleteMapping("/sessoes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluirSessao(@PathVariable Long id, @AuthenticationPrincipal UsuarioLogado aluno) {
        historicoService.excluir(aluno.getId(), id);
    }

    // ---------- Evolução ----------

    @GetMapping("/estatisticas")
    public EstatisticasResponse estatisticas(@RequestParam(defaultValue = "MESES_3") Periodo periodo,
                                             @AuthenticationPrincipal UsuarioLogado aluno) {
        return estatisticasService.doAluno(aluno.getId(), periodo);
    }

    @GetMapping("/estatisticas/exercicios/{exercicioId}")
    public EvolucaoDoExercicioResponse evolucaoDoExercicio(@PathVariable Long exercicioId,
                                                           @RequestParam(defaultValue = "MESES_3") Periodo periodo,
                                                           @AuthenticationPrincipal UsuarioLogado aluno) {
        return estatisticasService.exercicioDoAluno(aluno.getId(), exercicioId, periodo);
    }

    @GetMapping("/estatisticas/pdf")
    public ResponseEntity<byte[]> estatisticasPdf(@RequestParam(defaultValue = "MESES_3") Periodo periodo,
                                                  @AuthenticationPrincipal UsuarioLogado aluno) {
        EstatisticasResponse dados = estatisticasService.doAluno(aluno.getId(), periodo);
        return RespostaPdf.evolucao(dados, relatorio.gerar(dados,
                corridaService.painel(aluno.getId()), medidaService.listar(aluno.getId())));
    }
}
