package io.github.gvpoliveira.apptreino.service;

import io.github.gvpoliveira.apptreino.dto.AlunoRef;
import io.github.gvpoliveira.apptreino.dto.CardioDoTreino;
import io.github.gvpoliveira.apptreino.dto.ExercicioCatalogoResponse;
import io.github.gvpoliveira.apptreino.dto.TreinoEdicaoResponse;
import io.github.gvpoliveira.apptreino.dto.TreinoEdicaoResponse.RotinaRef;
import io.github.gvpoliveira.apptreino.dto.TreinoRequest;
import io.github.gvpoliveira.apptreino.exception.RecursoNaoEncontradoException;
import io.github.gvpoliveira.apptreino.exception.RegraDeNegocioException;
import io.github.gvpoliveira.apptreino.model.CardioPrevisto;
import io.github.gvpoliveira.apptreino.model.Exercicio;
import io.github.gvpoliveira.apptreino.model.ExercicioTreino;
import io.github.gvpoliveira.apptreino.model.Rotina;
import io.github.gvpoliveira.apptreino.model.Treino;
import io.github.gvpoliveira.apptreino.model.enums.TipoDivisao;
import io.github.gvpoliveira.apptreino.repository.ExercicioRepository;
import io.github.gvpoliveira.apptreino.repository.SessaoRepository;
import io.github.gvpoliveira.apptreino.repository.TreinoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.format.TextStyle;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/** A professora monta os treinos de uma rotina: exercícios, séries, descanso e observações. */
@Service
public class TreinoService {

    private static final Locale PT_BR = Locale.forLanguageTag("pt-BR");

    private final TreinoRepository treinoRepository;
    private final ExercicioRepository exercicioRepository;
    private final SessaoRepository sessaoRepository;
    private final RotinaService rotinaService;

    public TreinoService(TreinoRepository treinoRepository, ExercicioRepository exercicioRepository,
                         SessaoRepository sessaoRepository, RotinaService rotinaService) {
        this.treinoRepository = treinoRepository;
        this.exercicioRepository = exercicioRepository;
        this.sessaoRepository = sessaoRepository;
        this.rotinaService = rotinaService;
    }

    /** Adiciona um treino no fim da rotina, com a próxima letra (A, B, C...). */
    @Transactional
    public Long criar(Long professoraId, Long rotinaId, TreinoRequest dados) {
        Rotina rotina = rotinaService.rotinaDaProfessora(professoraId, rotinaId);
        if (rotina.getTreinos().size() >= 26) {
            throw new RegraDeNegocioException("Uma rotina pode ter no máximo 26 treinos (de A a Z).");
        }
        DayOfWeek dia = diaValidado(rotina, null, dados.diaSemana());

        Treino treino = rotina.adicionarTreino(rotina.proximaLetra(), dados.nome().strip(), dia);
        montarExercicios(treino, dados.exercicios());
        treino.trocarCardios(cardios(dados));
        // saveAndFlush pra o banco gerar o id do treino novo agora (o cascade salva tudo pela rotina)
        treinoRepository.saveAndFlush(treino);
        return treino.getId();
    }

    @Transactional(readOnly = true)
    public TreinoEdicaoResponse buscar(Long professoraId, Long treinoId) {
        Treino treino = treinoDaProfessora(professoraId, treinoId);
        Rotina rotina = treino.getRotina();
        List<DayOfWeek> diasOcupados = rotina.getTreinos().stream()
                .filter(outro -> !outro.equals(treino))
                .map(Treino::getDiaSemana)
                .filter(Objects::nonNull)
                .sorted()
                .toList();

        List<TreinoEdicaoResponse.Exercicio> exercicios = treino.getExercicios().stream()
                .map(et -> new TreinoEdicaoResponse.Exercicio(
                        ExercicioCatalogoResponse.de(et.getExercicio()), et.getDescansoSegundos(), et.getObservacao(),
                        et.getSeries().stream()
                                .map(s -> new TreinoEdicaoResponse.Serie(s.getTipo(), s.getRepsMin(), s.getRepsMax(),
                                        s.getCarga(), s.getSobraAlvo()))
                                .toList()))
                .toList();

        return new TreinoEdicaoResponse(treino.getId(), treino.getLetra(), treino.getNome(), treino.getDiaSemana(),
                new RotinaRef(rotina.getId(), rotina.getNome(), rotina.getTipoDivisao(),
                        new AlunoRef(rotina.getAluno().getId(), rotina.getAluno().getNome()), diasOcupados),
                exercicios, treino.getCardios().stream().map(CardioDoTreino::de).toList());
    }

    /**
     * Monta o treino de novo com o que veio. Se o aluno estiver no meio deste treino
     * quando a professora salvar, ele recebe "recarregue a página" ao finalizar: as séries
     * antigas deixam de existir. O histórico dele não muda.
     */
    @Transactional
    public void editar(Long professoraId, Long treinoId, TreinoRequest dados) {
        Treino treino = treinoDaProfessora(professoraId, treinoId);
        treino.editar(dados.nome().strip(), diaValidado(treino.getRotina(), treino, dados.diaSemana()));
        treino.limparExercicios();
        montarExercicios(treino, dados.exercicios());
        treino.trocarCardios(cardios(dados));
    }

    private static List<CardioPrevisto> cardios(TreinoRequest dados) {
        return dados.cardios().stream()
                .map(c -> new CardioPrevisto(c.momento(), c.tipo(), c.minutos(), c.velocidadeKmh(), c.inclinacao(),
                        c.nivel(), c.distanciaKm(), Textos.ouNulo(c.observacao())))
                .toList();
    }

    @Transactional
    public void remover(Long professoraId, Long treinoId) {
        Treino treino = treinoDaProfessora(professoraId, treinoId);
        if (sessaoRepository.existsByTreinoId(treinoId)) {
            // As sessões apontam pro treino: apagar quebraria o histórico do aluno
            throw new RegraDeNegocioException(
                    "Esse treino já foi feito pelo aluno e faz parte do histórico. Edite em vez de remover.");
        }
        treino.getRotina().removerTreino(treino);
    }

    private Treino treinoDaProfessora(Long professoraId, Long treinoId) {
        return treinoRepository.buscarDaProfessora(treinoId, professoraId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Treino não encontrado."));
    }

    /** Por dia da semana: o dia é obrigatório e não pode repetir. Em sequência: não tem dia. */
    private static DayOfWeek diaValidado(Rotina rotina, Treino treinoAtual, DayOfWeek dia) {
        if (rotina.getTipoDivisao() == TipoDivisao.SEQUENCIA) {
            return null;
        }
        if (dia == null) {
            throw new RegraDeNegocioException("Escolha o dia da semana do treino.");
        }
        boolean ocupado = rotina.getTreinos().stream()
                .anyMatch(outro -> !outro.equals(treinoAtual) && outro.getDiaSemana() == dia);
        if (ocupado) {
            String artigo = dia == DayOfWeek.SATURDAY || dia == DayOfWeek.SUNDAY ? "no" : "na";
            throw new RegraDeNegocioException("Já existe um treino " + artigo + " "
                    + dia.getDisplayName(TextStyle.FULL, PT_BR) + ".");
        }
        return dia;
    }

    private void montarExercicios(Treino treino, List<TreinoRequest.Exercicio> exercicios) {
        // Uma consulta só pra todos os exercícios do catálogo usados no treino
        List<Long> ids = exercicios.stream().map(TreinoRequest.Exercicio::exercicioId).distinct().toList();
        Map<Long, Exercicio> catalogo = exercicioRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Exercicio::getId, Function.identity()));
        if (catalogo.size() != ids.size()) {
            throw new RegraDeNegocioException("Um dos exercícios não existe mais no catálogo. Recarregue a página.");
        }

        for (TreinoRequest.Exercicio dados : exercicios) {
            ExercicioTreino exercicio = treino.adicionarExercicio(catalogo.get(dados.exercicioId()),
                    dados.descansoSegundos(), Textos.ouNulo(dados.observacao()));
            for (TreinoRequest.Serie serie : dados.series()) {
                exercicio.adicionarSerie(serie.tipo(), serie.repsMin(), serie.repsMax(), serie.carga(),
                        serie.sobraAlvo());
            }
        }
    }
}
