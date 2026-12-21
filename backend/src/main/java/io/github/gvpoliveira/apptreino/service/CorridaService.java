package io.github.gvpoliveira.apptreino.service;

import io.github.gvpoliveira.apptreino.dto.AlunoRef;
import io.github.gvpoliveira.apptreino.dto.CorridaRequest;
import io.github.gvpoliveira.apptreino.dto.CorridaResponse;
import io.github.gvpoliveira.apptreino.dto.CorridasDeHojeResponse;
import io.github.gvpoliveira.apptreino.dto.CorridasResponse;
import io.github.gvpoliveira.apptreino.dto.PlanoCorridaRequest;
import io.github.gvpoliveira.apptreino.dto.PlanoCorridaResponse;
import io.github.gvpoliveira.apptreino.exception.RecursoNaoEncontradoException;
import io.github.gvpoliveira.apptreino.exception.RegraDeNegocioException;
import io.github.gvpoliveira.apptreino.model.Corrida;
import io.github.gvpoliveira.apptreino.model.CorridaPrevista;
import io.github.gvpoliveira.apptreino.model.PlanoCorrida;
import io.github.gvpoliveira.apptreino.model.Usuario;
import io.github.gvpoliveira.apptreino.repository.CorridaRepository;
import io.github.gvpoliveira.apptreino.repository.PlanoCorridaRepository;
import io.github.gvpoliveira.apptreino.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Corrida: a professora monta o plano por semanas e o aluno registra o que correu, com o resumo
 * do relógio ou do Strava. O aluno vê e mexe só nas próprias corridas; a professora vê as dos
 * alunos dela e monta ou encerra o plano, mas não registra corrida (quem correu é quem sabe).
 */
@Service
public class CorridaService {

    private final CorridaRepository corridaRepository;
    private final PlanoCorridaRepository planoRepository;
    private final UsuarioRepository usuarioRepository;
    private final Clock clock;

    public CorridaService(CorridaRepository corridaRepository, PlanoCorridaRepository planoRepository,
                          UsuarioRepository usuarioRepository, Clock clock) {
        this.corridaRepository = corridaRepository;
        this.planoRepository = planoRepository;
        this.usuarioRepository = usuarioRepository;
        this.clock = clock;
    }

    // ---------- A página de corrida ----------

    @Transactional(readOnly = true)
    public CorridasResponse painel(Long alunoId) {
        Usuario aluno = usuarioRepository.findById(alunoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Aluno não encontrado."));
        return painel(aluno);
    }

    /** A mesma página, vista pela professora. Aluno de outra professora responde 404. */
    @Transactional(readOnly = true)
    public CorridasResponse painelDoAluno(Long professoraId, Long alunoId) {
        return painel(alunoDaProfessora(professoraId, alunoId));
    }

    private CorridasResponse painel(Usuario aluno) {
        LocalDate hoje = LocalDate.now(clock);
        List<Corrida> corridas = corridaRepository.findByAlunoIdOrderByDataDescIdDesc(aluno.getId());
        List<CorridasResponse.ResumoDaSemana> semanas = ResumoDeCorridas.semanas(corridas, hoje);
        PlanoCorridaResponse plano = planoRepository.findByAlunoIdAndAtivoTrue(aluno.getId())
                .map(p -> paraResposta(p, corridas, hoje))
                .orElse(null);
        return new CorridasResponse(new AlunoRef(aluno.getId(), aluno.getNome()), hoje, plano, semanas,
                ResumoDeCorridas.alertas(corridas, semanas, hoje),
                corridas.stream().map(CorridaResponse::de).toList());
    }

    // ---------- O aviso do início ----------

    /**
     * As corridas do plano ativo marcadas pra hoje (pelo dia que a professora escolheu), feitas ou
     * não. Sem plano, fora das semanas dele ou sem corrida marcada pra hoje, a lista vem vazia.
     * Corrida sem dia não entra: o aluno escolhe quando fazer, então ela não é "de hoje".
     */
    @Transactional(readOnly = true)
    public CorridasDeHojeResponse corridasDeHoje(Long alunoId) {
        LocalDate hoje = LocalDate.now(clock);
        List<PlanoCorridaResponse.CorridaPrevista> corridas = planoRepository.findByAlunoIdAndAtivoTrue(alunoId)
                .map(plano -> {
                    int semana = plano.semanaDe(hoje);
                    return plano.getCorridas().stream()
                            .filter(p -> p.getSemana() == semana && p.getDiaSemana() == hoje.getDayOfWeek())
                            .map(p -> previstaParaResposta(p, plano.inicioDaSemana(semana),
                                    corridaRepository.findByPrevistaId(p.getId()).orElse(null)))
                            .toList();
                })
                .orElse(List.of());
        return new CorridasDeHojeResponse(hoje, corridas);
    }

    // ---------- Registro, pelo aluno ----------

    @Transactional
    public CorridaResponse registrar(Long alunoId, CorridaRequest dados) {
        Corrida corrida = new Corrida(usuarioRepository.getReferenceById(alunoId), clock.instant());
        corrida.registrar(dadosValidados(alunoId, null, dados));
        return CorridaResponse.de(corridaRepository.save(corrida));
    }

    /** Correção: vale o que veio, inteiro (é assim que a tela manda, com todos os campos). */
    @Transactional
    public CorridaResponse corrigir(Long alunoId, Long corridaId, CorridaRequest dados) {
        Corrida corrida = corridaDoAluno(alunoId, corridaId);
        corrida.registrar(dadosValidados(alunoId, corrida, dados));
        return CorridaResponse.de(corrida);
    }

    @Transactional
    public void excluir(Long alunoId, Long corridaId) {
        corridaRepository.delete(corridaDoAluno(alunoId, corridaId));
    }

    private Corrida corridaDoAluno(Long alunoId, Long corridaId) {
        return corridaRepository.findByIdAndAlunoId(corridaId, alunoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Corrida não encontrada."));
    }

    private Corrida.Dados dadosValidados(Long alunoId, Corrida atual, CorridaRequest dados) {
        if (dados.data().isAfter(LocalDate.now(clock))) {
            throw new RegraDeNegocioException("A data da corrida não pode ser no futuro.");
        }
        return new Corrida.Dados(prevista(alunoId, atual, dados.previstaId()), dados.data(), dados.tipo(),
                dados.local(), dados.distanciaKm(), dados.duracaoSeg(), dados.esforco(), dados.dorNivel(),
                new HashSet<>(dados.dorLocais()), Textos.ouNulo(dados.dorOutroLocal()), dados.dorDiaSeguinte(),
                Textos.ouNulo(dados.observacao()));
    }

    /**
     * A corrida do plano que este registro cumpre. Na correção, manter a mesma prevista sempre
     * vale (mesmo que o plano já tenha sido encerrado). Fora isso, ela tem que estar no plano
     * ativo do aluno e não pode ter sido registrada por outra corrida.
     */
    private CorridaPrevista prevista(Long alunoId, Corrida atual, Long previstaId) {
        if (previstaId == null) {
            return null;
        }
        if (atual != null && atual.getPrevista() != null && previstaId.equals(atual.getPrevista().getId())) {
            return atual.getPrevista();
        }
        CorridaPrevista prevista = planoRepository.findByAlunoIdAndAtivoTrue(alunoId).stream()
                .flatMap(plano -> plano.getCorridas().stream())
                .filter(p -> previstaId.equals(p.getId()))
                .findFirst()
                .orElseThrow(() -> new RegraDeNegocioException(
                        "Essa corrida não está mais no plano. Recarregue a página."));
        Optional<Corrida> jaFeita = corridaRepository.findByPrevistaId(previstaId);
        if (jaFeita.isPresent() && !jaFeita.get().equals(atual)) {
            throw new RegraDeNegocioException("Essa corrida do plano já foi registrada. Corrija o registro dela.");
        }
        return prevista;
    }

    // ---------- O plano, pela professora ----------

    /** O resultado do PUT: o plano gravado e se ele é novo (201) ou se a professora editou o que já existia (200). */
    public record PlanoSalvo(PlanoCorridaResponse plano, boolean novo) {
    }

    /**
     * Cria o plano ativo do aluno ou edita o que já existe. É PUT porque o aluno tem um plano ativo
     * só: o endereço (/alunos/7/plano-corrida) já diz qual é.
     */
    @Transactional
    public PlanoSalvo salvarPlano(Long professoraId, Long alunoId, PlanoCorridaRequest dados) {
        Usuario aluno = alunoDaProfessora(professoraId, alunoId);
        Optional<PlanoCorrida> existente = planoRepository.findByAlunoIdAndAtivoTrue(alunoId);
        PlanoCorrida plano = existente.orElseGet(() ->
                new PlanoCorrida(aluno, usuarioRepository.getReferenceById(professoraId), clock.instant()));
        plano.editar(dados.nome().strip(), Textos.ouNulo(dados.objetivo()), dados.dataInicio(), dados.semanas().size());
        plano.editarCorridas(corridas(dados));
        planoRepository.save(plano);
        // Grava agora: a corrida prevista que saiu do plano precisa sumir do banco (e soltar a
        // corrida feita que apontava pra ela) antes de montar a resposta com o que já foi feito
        planoRepository.flush();
        List<Corrida> feitas = corridaRepository.findByAlunoIdOrderByDataDescIdDesc(alunoId);
        return new PlanoSalvo(paraResposta(plano, feitas, LocalDate.now(clock)), existente.isEmpty());
    }

    /** Encerra o plano ativo. Ele não é apagado: as corridas feitas continuam ligadas a ele. */
    @Transactional
    public void encerrarPlano(Long professoraId, Long alunoId) {
        alunoDaProfessora(professoraId, alunoId);
        PlanoCorrida plano = planoRepository.findByAlunoIdAndAtivoTrue(alunoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Esse aluno não tem plano de corrida."));
        plano.encerrar();
    }

    private static List<PlanoCorrida.DadosCorrida> corridas(PlanoCorridaRequest dados) {
        List<PlanoCorrida.DadosCorrida> corridas = new ArrayList<>();
        for (int i = 0; i < dados.semanas().size(); i++) {
            for (PlanoCorridaRequest.Corrida c : dados.semanas().get(i).corridas()) {
                corridas.add(new PlanoCorrida.DadosCorrida(c.id(), i + 1, c.diaSemana(), c.tipo(), c.duracaoMin(),
                        c.distanciaKm(), c.paceDeSeg(), c.paceAteSeg(), Textos.ouNulo(c.descricao())));
            }
        }
        return corridas;
    }

    private static PlanoCorridaResponse paraResposta(PlanoCorrida plano, List<Corrida> feitas, LocalDate hoje) {
        Map<Long, Corrida> feitaPorPrevista = feitas.stream()
                .filter(c -> c.getPrevista() != null)
                .collect(Collectors.toMap(c -> c.getPrevista().getId(), Function.identity()));
        Map<Integer, List<CorridaPrevista>> porSemana = plano.getCorridas().stream()
                .collect(Collectors.groupingBy(CorridaPrevista::getSemana));

        List<PlanoCorridaResponse.SemanaDoPlano> semanas = new ArrayList<>();
        for (int numero = 1; numero <= plano.getSemanas(); numero++) {
            LocalDate inicio = plano.inicioDaSemana(numero);
            List<PlanoCorridaResponse.CorridaPrevista> corridas = porSemana.getOrDefault(numero, List.of()).stream()
                    .map(p -> previstaParaResposta(p, inicio, feitaPorPrevista.get(p.getId())))
                    .toList();
            semanas.add(new PlanoCorridaResponse.SemanaDoPlano(numero, inicio, inicio.plusDays(6), corridas));
        }
        return new PlanoCorridaResponse(plano.getId(), plano.getNome(), plano.getObjetivo(), plano.getDataInicio(),
                plano.inicioDaSemana(plano.getSemanas()).plusDays(6), plano.getSemanas(), plano.semanaDe(hoje), semanas);
    }

    /** Uma corrida prevista como a tela recebe. segunda é o início da semana dela; feita, o registro (ou nulo). */
    private static PlanoCorridaResponse.CorridaPrevista previstaParaResposta(CorridaPrevista p, LocalDate segunda,
                                                                           Corrida feita) {
        return new PlanoCorridaResponse.CorridaPrevista(p.getId(), p.getDiaSemana(), diaNaSemana(segunda, p.getDiaSemana()),
                p.getTipo(), p.getDuracaoMin(), p.getDistanciaKm(), p.getPaceDeSeg(), p.getPaceAteSeg(),
                p.getDescricao(), feita(feita));
    }

    /** A data do dia da semana numa semana do plano, que começa na segunda (MONDAY = 1, SUNDAY = 7). */
    private static LocalDate diaNaSemana(LocalDate segunda, DayOfWeek dia) {
        return dia == null ? null : segunda.plusDays(dia.getValue() - 1L);
    }

    private static PlanoCorridaResponse.Feita feita(Corrida c) {
        return c == null ? null
                : new PlanoCorridaResponse.Feita(c.getId(), c.getData(), c.getDistanciaKm(), c.getDuracaoSeg(), c.paceSeg());
    }

    private Usuario alunoDaProfessora(Long professoraId, Long alunoId) {
        return usuarioRepository.findByIdAndProfessorId(alunoId, professoraId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Aluno não encontrado."));
    }
}
