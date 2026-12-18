package io.github.gvpoliveira.apptreino.service;

import io.github.gvpoliveira.apptreino.dto.CardioDoTreino;
import io.github.gvpoliveira.apptreino.dto.CorrecaoSessaoRequest;
import io.github.gvpoliveira.apptreino.dto.HistoricoResponse;
import io.github.gvpoliveira.apptreino.dto.NovaSessaoRequest;
import io.github.gvpoliveira.apptreino.dto.ResumoSessao.CardioFeito;
import io.github.gvpoliveira.apptreino.dto.ResumoSessao.Dor;
import io.github.gvpoliveira.apptreino.dto.SessaoDetalheResponse;
import io.github.gvpoliveira.apptreino.exception.RecursoNaoEncontradoException;
import io.github.gvpoliveira.apptreino.exception.RegraDeNegocioException;
import io.github.gvpoliveira.apptreino.model.Cardio;
import io.github.gvpoliveira.apptreino.model.Exercicio;
import io.github.gvpoliveira.apptreino.model.SerieFeita;
import io.github.gvpoliveira.apptreino.model.SeriePrevista;
import io.github.gvpoliveira.apptreino.model.Sessao;
import io.github.gvpoliveira.apptreino.repository.SessaoRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Slice;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * O histórico do aluno: ver os treinos feitos, corrigir o que foi registrado errado (e completar o
 * que ficou sem marcar) e excluir.
 * <p>
 * Corrigir e excluir também consertam a carga prevista. Ela acompanha a carga do último treino
 * (ver SeriePrevista.acompanharCarga), então mexer no último treino de uma série muda a carga
 * prevista dela; mexer num treino antigo, não.
 */
@Service
public class HistoricoService {

    /** Treinos por página do histórico. */
    static final int TAMANHO_DA_PAGINA = 20;

    private final SessaoRepository sessaoRepository;

    public HistoricoService(SessaoRepository sessaoRepository) {
        this.sessaoRepository = sessaoRepository;
    }

    @Transactional(readOnly = true)
    public HistoricoResponse listar(Long alunoId, int pagina) {
        if (pagina < 0) {
            throw new RegraDeNegocioException("Página inválida.");
        }
        Slice<Sessao> fatia = sessaoRepository.findByAlunoIdOrderByDataDescIdDesc(alunoId,
                PageRequest.of(pagina, TAMANHO_DA_PAGINA));
        // As séries, os cardios e o treino de cada sessão vêm em lote (default_batch_fetch_size),
        // com uma consulta pra página inteira, e não uma por sessão
        List<HistoricoResponse.Item> itens = fatia.stream().map(HistoricoService::item).toList();
        return new HistoricoResponse(itens, pagina, fatia.hasNext());
    }

    @Transactional(readOnly = true)
    public SessaoDetalheResponse detalhe(Long alunoId, Long sessaoId) {
        Sessao sessao = sessaoDoAluno(alunoId, sessaoId);

        // Agrupa pelo id do exercício do catálogo. LinkedHashMap: os exercícios na ordem em que foram
        // feitos; depois, os que ficaram sem nenhuma série marcada, na ordem do treino.
        Map<Long, Exercicio> exercicios = new LinkedHashMap<>();
        Map<Long, List<SerieFeita>> feitas = new HashMap<>();
        for (SerieFeita serie : sessao.getSeries()) {
            exercicios.putIfAbsent(serie.getExercicio().getId(), serie.getExercicio());
            feitas.computeIfAbsent(serie.getExercicio().getId(), id -> new ArrayList<>()).add(serie);
        }
        Map<Long, List<SeriePrevista>> naoFeitas = new HashMap<>();
        for (SeriePrevista prevista : sessao.seriesNaoFeitas()) {
            Exercicio exercicio = prevista.getExercicioTreino().getExercicio();
            exercicios.putIfAbsent(exercicio.getId(), exercicio);
            naoFeitas.computeIfAbsent(exercicio.getId(), id -> new ArrayList<>()).add(prevista);
        }

        List<SessaoDetalheResponse.Exercicio> resposta = exercicios.values().stream()
                .map(exercicio -> new SessaoDetalheResponse.Exercicio(exercicio.getNome(), exercicio.isCargaPorHalter(),
                        exercicio.isPorTempo(),
                        feitas.getOrDefault(exercicio.getId(), List.of()).stream()
                                .sorted(Comparator.comparingInt(SerieFeita::getPrevistoOrdem))
                                .map(HistoricoService::serie)
                                .toList(),
                        naoFeitas.getOrDefault(exercicio.getId(), List.of()).stream()
                                .map(HistoricoService::naoFeita)
                                .toList()))
                .toList();

        return new SessaoDetalheResponse(sessao.getId(), sessao.getData(), sessao.getRegistradaEm(),
                sessao.getTreino().getLetra(), sessao.getTreino().getNome(), sessao.getObservacao(), Dor.da(sessao),
                resposta, sessao.getCardios().stream().map(CardioFeito::de).toList(),
                sessao.getTreino().getCardios().stream().map(CardioDoTreino::de).toList());
    }

    /**
     * Troca o que foi registrado pelo que veio. Série que não veio sai do treino; série em "novas"
     * entra (o aluno fez e não marcou). Se esta sessão é o último treino de uma série, a carga
     * prevista dela acompanha a correção (ver SerieFeita.corrigir e SeriePrevista.acompanharCarga).
     * Sem save(): a sessão veio do banco nesta transação, e o Hibernate grava as mudanças no fim.
     * Se uma regra falhar no meio, a exceção desfaz a transação inteira: nada muda.
     */
    @Transactional
    public void corrigir(Long alunoId, Long sessaoId, CorrecaoSessaoRequest dados) {
        Sessao sessao = sessaoDoAluno(alunoId, sessaoId);

        // Antes de acrescentar as novas: elas ainda não têm id
        Map<Long, SerieFeita> naoCorrigidas = new HashMap<>();
        for (SerieFeita serie : sessao.getSeries()) {
            naoCorrigidas.put(serie.getId(), serie);
        }

        Map<Long, SeriePrevista> podemEntrar = new HashMap<>();
        for (SeriePrevista prevista : sessao.seriesNaoFeitas()) {
            podemEntrar.put(prevista.getId(), prevista);
        }
        List<SerieFeita> novas = new ArrayList<>();
        for (NovaSessaoRequest.SerieFeita dadosDaNova : dados.novas()) {
            SeriePrevista prevista = podemEntrar.remove(dadosDaNova.seriePrevistaId());
            if (prevista == null) {
                // Ou não é deste treino, ou já está nele, ou veio duas vezes (a primeira já tirou do mapa)
                throw new RegraDeNegocioException(
                        "Uma das séries acrescentadas não é deste treino, ou já está nele. Recarregue a página.");
            }
            // Igual ao registro: a série feita guarda a cópia do previsto antes de ele mudar
            novas.add(sessao.registrarSerie(prevista, dadosDaNova.carga(), dadosDaNova.reps(), dadosDaNova.sobra()));
        }

        // Já com as novas: elas também podem ter um treino mais novo
        Set<Long> comTreinoDepois = sessaoRepository.seriesComTreinoDepois(sessao);

        for (CorrecaoSessaoRequest.Serie dadosDaSerie : dados.series()) {
            SerieFeita serie = naoCorrigidas.remove(dadosDaSerie.id());
            if (serie == null) {
                // Ou não é deste treino, ou veio duas vezes (a primeira já tirou ela do mapa)
                throw new RegraDeNegocioException("Uma das séries não é deste treino, ou veio repetida. Recarregue a página.");
            }
            serie.corrigir(dadosDaSerie.carga(), dadosDaSerie.reps(), dadosDaSerie.sobra(),
                    ehDoUltimoTreino(serie, comTreinoDepois));
        }
        // O que sobrou no mapa não veio na correção: o aluno tirou do treino
        for (SerieFeita removida : naoCorrigidas.values()) {
            sessao.removerSerie(removida, ehDoUltimoTreino(removida, comTreinoDepois));
        }
        for (SerieFeita nova : novas) {
            if (ehDoUltimoTreino(nova, comTreinoDepois)) {
                nova.getSeriePrevista().acompanharCarga(nova.getCarga());
            }
        }

        sessao.trocarCardios(dados.cardios().stream()
                .map(c -> new Cardio(c.tipo(), c.minutos(), c.velocidadeKmh(), c.inclinacao(), c.nivel(),
                        c.distanciaKm()))
                .toList());
        sessao.corrigirObservacao(Textos.ouNulo(dados.observacao()));
        if (dados.dor() != null) {
            sessao.registrarDor(dados.dor().nivel(), Set.copyOf(dados.dor().locais()),
                    Textos.ouNulo(dados.dor().outroLocal()));
        }
    }

    @Transactional
    public void excluir(Long alunoId, Long sessaoId) {
        Sessao sessao = sessaoDoAluno(alunoId, sessaoId);
        Set<Long> comTreinoDepois = sessaoRepository.seriesComTreinoDepois(sessao);
        for (SerieFeita serie : sessao.getSeries()) {
            if (ehDoUltimoTreino(serie, comTreinoDepois)) {
                serie.voltarCargaPrevista();
            }
        }
        // As séries, o cardio e a dor vão junto (cascade e "on delete cascade" no banco)
        sessaoRepository.delete(sessao);
    }

    /** Nenhum treino mais novo tem essa série: a carga prevista dela veio desta sessão. */
    private static boolean ehDoUltimoTreino(SerieFeita serie, Set<Long> comTreinoDepois) {
        return serie.getSeriePrevista() != null && !comTreinoDepois.contains(serie.getSeriePrevista().getId());
    }

    private Sessao sessaoDoAluno(Long alunoId, Long sessaoId) {
        return sessaoRepository.findByIdAndAlunoId(sessaoId, alunoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Treino não encontrado no seu histórico."));
    }

    private static HistoricoResponse.Item item(Sessao sessao) {
        // getId() de um exercício "preguiçoso" não vai ao banco: o id já está na série
        int exercicios = (int) sessao.getSeries().stream().map(serie -> serie.getExercicio().getId()).distinct().count();
        int minutosDeCardio = sessao.getCardios().stream().mapToInt(Cardio::getMinutos).sum();
        return new HistoricoResponse.Item(sessao.getId(), sessao.getData(), sessao.getTreino().getLetra(),
                sessao.getTreino().getNome(), exercicios, sessao.getSeries().size(), minutosDeCardio,
                sessao.getDorNivel());
    }

    private static SessaoDetalheResponse.SerieNaoFeita naoFeita(SeriePrevista prevista) {
        return new SessaoDetalheResponse.SerieNaoFeita(prevista.getId(), prevista.getOrdem(), prevista.getTipo(),
                prevista.getRepsMin(), prevista.getRepsMax(), prevista.getCarga(), prevista.getSobraAlvo());
    }

    private static SessaoDetalheResponse.Serie serie(SerieFeita serie) {
        return new SessaoDetalheResponse.Serie(serie.getId(), serie.getPrevistoOrdem(), serie.getPrevistoTipo(),
                serie.getPrevistoRepsMin(), serie.getPrevistoRepsMax(), serie.getPrevistoCarga(),
                serie.getPrevistoSobraAlvo(), serie.getCarga(), serie.getReps(), serie.getSobra());
    }
}
