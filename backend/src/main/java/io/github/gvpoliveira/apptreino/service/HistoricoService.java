package io.github.gvpoliveira.apptreino.service;

import io.github.gvpoliveira.apptreino.dto.CorrecaoSessaoRequest;
import io.github.gvpoliveira.apptreino.dto.HistoricoResponse;
import io.github.gvpoliveira.apptreino.dto.ResumoSessao.CardioFeito;
import io.github.gvpoliveira.apptreino.dto.ResumoSessao.Dor;
import io.github.gvpoliveira.apptreino.dto.SessaoDetalheResponse;
import io.github.gvpoliveira.apptreino.exception.RecursoNaoEncontradoException;
import io.github.gvpoliveira.apptreino.exception.RegraDeNegocioException;
import io.github.gvpoliveira.apptreino.model.Cardio;
import io.github.gvpoliveira.apptreino.model.Exercicio;
import io.github.gvpoliveira.apptreino.model.SerieFeita;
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
 * O histórico do aluno: ver os treinos feitos, corrigir o que foi registrado errado e excluir.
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

        // LinkedHashMap: os exercícios na ordem em que foram feitos
        Map<Exercicio, List<SerieFeita>> porExercicio = new LinkedHashMap<>();
        for (SerieFeita serie : sessao.getSeries()) {
            porExercicio.computeIfAbsent(serie.getExercicio(), e -> new ArrayList<>()).add(serie);
        }
        List<SessaoDetalheResponse.Exercicio> exercicios = porExercicio.entrySet().stream()
                .map(entrada -> new SessaoDetalheResponse.Exercicio(entrada.getKey().getNome(),
                        entrada.getKey().isCargaPorHalter(),
                        entrada.getValue().stream()
                                .sorted(Comparator.comparingInt(SerieFeita::getPrevistoOrdem))
                                .map(HistoricoService::serie)
                                .toList()))
                .toList();

        return new SessaoDetalheResponse(sessao.getId(), sessao.getData(), sessao.getRegistradaEm(),
                sessao.getTreino().getLetra(), sessao.getTreino().getNome(), sessao.getObservacao(), Dor.da(sessao),
                exercicios, sessao.getCardios().stream().map(CardioFeito::de).toList());
    }

    /**
     * Troca o que foi registrado pelo que veio. Série que não veio sai do treino. Se esta sessão é
     * o último treino de uma série, a carga prevista dela é corrigida junto (ver SerieFeita.corrigir).
     * Sem save(): a sessão veio do banco nesta transação, e o Hibernate grava as mudanças no fim.
     */
    @Transactional
    public void corrigir(Long alunoId, Long sessaoId, CorrecaoSessaoRequest dados) {
        Sessao sessao = sessaoDoAluno(alunoId, sessaoId);
        Set<Long> comTreinoDepois = sessaoRepository.seriesComTreinoDepois(sessao);

        Map<Long, SerieFeita> naoCorrigidas = new HashMap<>();
        for (SerieFeita serie : sessao.getSeries()) {
            naoCorrigidas.put(serie.getId(), serie);
        }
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

    private static SessaoDetalheResponse.Serie serie(SerieFeita serie) {
        return new SessaoDetalheResponse.Serie(serie.getId(), serie.getPrevistoOrdem(), serie.getPrevistoTipo(),
                serie.getPrevistoRepsMin(), serie.getPrevistoRepsMax(), serie.getPrevistoCarga(),
                serie.getPrevistoSobraAlvo(), serie.getCarga(), serie.getReps(), serie.getSobra());
    }
}
