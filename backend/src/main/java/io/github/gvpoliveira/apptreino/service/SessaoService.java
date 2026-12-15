package io.github.gvpoliveira.apptreino.service;

import io.github.gvpoliveira.apptreino.dto.NovaSessaoRequest;
import io.github.gvpoliveira.apptreino.exception.RegraDeNegocioException;
import io.github.gvpoliveira.apptreino.model.Cardio;
import io.github.gvpoliveira.apptreino.model.SerieFeita;
import io.github.gvpoliveira.apptreino.model.SeriePrevista;
import io.github.gvpoliveira.apptreino.model.Sessao;
import io.github.gvpoliveira.apptreino.model.Treino;
import io.github.gvpoliveira.apptreino.repository.SessaoRepository;
import io.github.gvpoliveira.apptreino.repository.TreinoRepository;
import io.github.gvpoliveira.apptreino.repository.UsuarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Registra o treino que o aluno fez hoje. */
@Service
public class SessaoService {

    private final TreinoRepository treinoRepository;
    private final SessaoRepository sessaoRepository;
    private final UsuarioRepository usuarioRepository;
    private final Clock clock;

    public SessaoService(TreinoRepository treinoRepository, SessaoRepository sessaoRepository,
                         UsuarioRepository usuarioRepository, Clock clock) {
        this.treinoRepository = treinoRepository;
        this.sessaoRepository = sessaoRepository;
        this.usuarioRepository = usuarioRepository;
        this.clock = clock;
    }

    /** Resultado do registro: o id e se a sessão foi criada agora ou já existia (envio repetido). */
    public record Registro(Long id, boolean nova) {
    }

    /** Quanto tempo um treino feito sem internet pode esperar pra ser enviado. */
    static final int DIAS_PARA_ENVIAR = 30;

    /**
     * O formato já foi conferido pelo @Valid no controller. Aqui ficam as regras que
     * dependem do banco: o treino tem que ser da rotina ativa do aluno, e cada série
     * tem que ser desse treino.
     *
     * @return o id da sessão e se ela foi criada agora (false: o mesmo idCliente já tinha sido gravado)
     */
    @Transactional
    public Registro registrar(Long alunoId, NovaSessaoRequest dados) {
        // Idempotência: o mesmo treino enviado de novo devolve o que já foi gravado, sem duplicar
        if (dados.idCliente() != null) {
            Optional<Sessao> jaGravada = sessaoRepository.findByAlunoIdAndIdCliente(alunoId, dados.idCliente());
            if (jaGravada.isPresent()) {
                return new Registro(jaGravada.get().getId(), false);
            }
        }
        LocalDate data = dataDoTreino(dados.data());

        Treino treino = treinoRepository.buscarDaRotinaAtiva(dados.treinoId(), alunoId)
                .orElseThrow(() -> new RegraDeNegocioException("Treino inválido."));

        // getReferenceById não consulta o banco: só cria uma referência pro aluno (basta o id pra gravar)
        Sessao sessao = new Sessao(usuarioRepository.getReferenceById(alunoId), treino, data,
                Instant.now(clock), Textos.ouNulo(dados.observacao()), dados.idCliente());

        Map<Long, SeriePrevista> seriesDoTreino = seriesPorId(treino);
        Set<Long> seriesJaRegistradas = new HashSet<>();
        for (NovaSessaoRequest.SerieFeita serie : dados.series()) {
            SeriePrevista prevista = seriesDoTreino.get(serie.seriePrevistaId());
            if (prevista == null) {
                throw new RegraDeNegocioException("Uma das séries não é deste treino. Recarregue a página.");
            }
            if (!seriesJaRegistradas.add(prevista.getId())) {
                throw new RegraDeNegocioException("A mesma série foi enviada duas vezes.");
            }
            // Aqui só registra: a série feita guarda a cópia do previsto de hoje, antes de ele mudar
            sessao.registrarSerie(prevista, serie.carga(), serie.reps(), serie.sobra());
        }

        for (NovaSessaoRequest.Cardio cardio : dados.cardios()) {
            sessao.adicionarCardio(new Cardio(cardio.tipo(), cardio.minutos(), cardio.velocidadeKmh(),
                    cardio.inclinacao(), cardio.nivel(), cardio.distanciaKm()));
        }

        NovaSessaoRequest.Dor dor = dados.dor();
        if (dor != null) {
            sessao.registrarDor(dor.nivel(), Set.copyOf(dor.locais()), Textos.ouNulo(dor.outroLocal()));
        }

        Sessao gravada = sessaoRepository.save(sessao);

        // A carga prevista acompanha a do último treino. Quase sempre é este; mas um treino feito sem
        // internet e enviado dias depois pode chegar quando já existe um mais novo, e aí ele não muda nada.
        Set<Long> comTreinoDepois = sessaoRepository.seriesComTreinoDepois(gravada);
        for (SerieFeita feita : gravada.getSeries()) {
            if (!comTreinoDepois.contains(feita.getSeriePrevista().getId())) {
                feita.getSeriePrevista().acompanharCarga(feita.getCarga());
            }
        }
        return new Registro(gravada.getId(), true);
    }

    /** Sem data, o treino é de hoje. Com data (enviado depois), não pode ser futura nem antiga demais. */
    private LocalDate dataDoTreino(LocalDate informada) {
        LocalDate hoje = LocalDate.now(clock);
        if (informada == null) {
            return hoje;
        }
        if (informada.isAfter(hoje)) {
            throw new RegraDeNegocioException("A data do treino não pode ser no futuro.");
        }
        if (informada.isBefore(hoje.minusDays(DIAS_PARA_ENVIAR))) {
            throw new RegraDeNegocioException("Esse treino é de mais de " + DIAS_PARA_ENVIAR
                    + " dias atrás e não pode mais ser enviado.");
        }
        return informada;
    }

    private static Map<Long, SeriePrevista> seriesPorId(Treino treino) {
        return treino.getExercicios().stream()
                .flatMap(exercicio -> exercicio.getSeries().stream())
                .collect(Collectors.toMap(SeriePrevista::getId, Function.identity()));
    }
}
