package io.github.gvpoliveira.apptreino.dev;

import io.github.gvpoliveira.apptreino.model.Cardio;
import io.github.gvpoliveira.apptreino.model.Exercicio;
import io.github.gvpoliveira.apptreino.model.ExercicioTreino;
import io.github.gvpoliveira.apptreino.model.Rotina;
import io.github.gvpoliveira.apptreino.model.SeriePrevista;
import io.github.gvpoliveira.apptreino.model.Sessao;
import io.github.gvpoliveira.apptreino.model.Treino;
import io.github.gvpoliveira.apptreino.model.Usuario;
import io.github.gvpoliveira.apptreino.model.enums.Dificuldade;
import io.github.gvpoliveira.apptreino.model.enums.Objetivo;
import io.github.gvpoliveira.apptreino.model.enums.TipoCardio;
import io.github.gvpoliveira.apptreino.model.enums.TipoDivisao;
import io.github.gvpoliveira.apptreino.repository.ExercicioRepository;
import io.github.gvpoliveira.apptreino.repository.RotinaRepository;
import io.github.gvpoliveira.apptreino.repository.SessaoRepository;
import io.github.gvpoliveira.apptreino.repository.UsuarioRepository;
import io.github.gvpoliveira.apptreino.usuarios.CadastroDeUsuarios;
import io.github.gvpoliveira.apptreino.usuarios.UsuariosConfigurados;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.Set;

import static io.github.gvpoliveira.apptreino.model.enums.TipoSerie.AQUECIMENTO;
import static io.github.gvpoliveira.apptreino.model.enums.TipoSerie.TRABALHO;

/**
 * Dados de exemplo pra desenvolver: a mesma rotina e o mesmo histórico do mock do
 * front (docs/js/mock/server.js), ligados às contas configuradas em app.usuarios.
 * <p>
 * Só rodam no perfil "dev" e só se ainda não existir nenhuma rotina. Não criam
 * usuários: as contas vêm do {@link CadastroDeUsuarios}, que roda antes (Order 1).
 */
@Component
@Profile("dev")
@Order(2)
public class DadosDeExemplo implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DadosDeExemplo.class);

    private final UsuariosConfigurados usuarios;
    private final UsuarioRepository usuarioRepository;
    private final ExercicioRepository exercicioRepository;
    private final RotinaRepository rotinaRepository;
    private final SessaoRepository sessaoRepository;
    private final Clock clock;

    public DadosDeExemplo(UsuariosConfigurados usuarios, UsuarioRepository usuarioRepository,
                          ExercicioRepository exercicioRepository, RotinaRepository rotinaRepository,
                          SessaoRepository sessaoRepository, Clock clock) {
        this.usuarios = usuarios;
        this.usuarioRepository = usuarioRepository;
        this.exercicioRepository = exercicioRepository;
        this.rotinaRepository = rotinaRepository;
        this.sessaoRepository = sessaoRepository;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (rotinaRepository.count() > 0) {
            return;
        }
        Optional<Usuario> professoraConfigurada = buscar(usuarios.professora());
        Optional<Usuario> alunoConfigurado = buscar(usuarios.aluno());
        if (professoraConfigurada.isEmpty() || alunoConfigurado.isEmpty()) {
            log.info("Dados de exemplo não criados: configure a professora e o aluno em app.usuarios.");
            return;
        }
        Usuario professora = professoraConfigurada.get();
        Usuario aluno = alunoConfigurado.get();
        LocalDate hoje = LocalDate.now(clock);

        Rotina rotina = new Rotina(aluno, professora, "Rotina de dezembro", Objetivo.HIPERTROFIA,
                Dificuldade.INICIANTE, TipoDivisao.SEQUENCIA, 3,
                "Descanse de 60 a 90 segundos entre as séries. "
                        + "Se sentir dor nas articulações, pare o exercício e me avise.",
                hoje.minusDays(14));

        Treino treinoA = rotina.adicionarTreino("A", "Treino A: pernas", null);
        treinoA.adicionarExercicio(exercicio("Agachamento livre", "Pernas", false), 120, null)
                .adicionarSerie(AQUECIMENTO, 10, 12, 20.0, null)
                .adicionarSerie(TRABALHO, 8, 10, 50.0, 2)
                .adicionarSerie(TRABALHO, 8, 10, 50.0, 2)
                .adicionarSerie(TRABALHO, 8, 10, 50.0, 2);
        treinoA.adicionarExercicio(exercicio("Leg press 45°", "Pernas", false), 90, null)
                .adicionarSerie(TRABALHO, 10, 12, 120.0, 2)
                .adicionarSerie(TRABALHO, 10, 12, 120.0, 2)
                .adicionarSerie(TRABALHO, 10, 12, 120.0, 2);
        treinoA.adicionarExercicio(exercicio("Cadeira extensora", "Pernas", false), 60, null)
                .adicionarSerie(TRABALHO, 12, 15, 35.0, 1)
                .adicionarSerie(TRABALHO, 12, 15, 35.0, 1);
        treinoA.adicionarExercicio(exercicio("Mesa flexora", "Pernas", false), 60, null)
                .adicionarSerie(TRABALHO, 10, 12, 30.0, 1)
                .adicionarSerie(TRABALHO, 10, 12, 30.0, 1);
        treinoA.adicionarExercicio(exercicio("Panturrilha em pé", "Pernas", false), 45, null)
                .adicionarSerie(TRABALHO, 12, 15, 40.0, null)
                .adicionarSerie(TRABALHO, 12, 15, 40.0, null);

        Treino treinoB = rotina.adicionarTreino("B", "Treino B: peito e tríceps", null);
        ExercicioTreino supino = treinoB
                .adicionarExercicio(exercicio("Supino reto com barra", "Peito", false), 90,
                        "Se bater 10 em todas, sobe 2 kg")
                .adicionarSerie(AQUECIMENTO, 12, 15, 20.0, null)
                .adicionarSerie(AQUECIMENTO, 8, 10, 30.0, null)
                .adicionarSerie(TRABALHO, 8, 10, 40.0, 2)
                .adicionarSerie(TRABALHO, 8, 10, 40.0, 2);
        ExercicioTreino crucifixo = treinoB
                .adicionarExercicio(exercicio("Crucifixo com halteres", "Peito", true), 60, "Desce em 3 segundos")
                .adicionarSerie(TRABALHO, 10, 12, 12.0, 2)
                .adicionarSerie(TRABALHO, 10, 12, 12.0, 2)
                .adicionarSerie(TRABALHO, 10, 12, 12.0, 2);
        ExercicioTreino triceps = treinoB
                .adicionarExercicio(exercicio("Tríceps na polia com corda", "Tríceps", false), 60, null)
                .adicionarSerie(AQUECIMENTO, 12, 15, 10.0, null)
                .adicionarSerie(TRABALHO, 10, 12, 20.0, 1)
                .adicionarSerie(TRABALHO, 10, 12, 20.0, 1);

        Treino treinoC = rotina.adicionarTreino("C", "Treino C: costas e bíceps", null);
        treinoC.adicionarExercicio(exercicio("Puxada frontal", "Costas", false), 90, null)
                .adicionarSerie(TRABALHO, 8, 10, 45.0, 2)
                .adicionarSerie(TRABALHO, 8, 10, 45.0, 2)
                .adicionarSerie(TRABALHO, 8, 10, 45.0, 2);
        treinoC.adicionarExercicio(exercicio("Remada baixa", "Costas", false), 90, null)
                .adicionarSerie(TRABALHO, 10, 12, 40.0, 2)
                .adicionarSerie(TRABALHO, 10, 12, 40.0, 2)
                .adicionarSerie(TRABALHO, 10, 12, 40.0, 2);
        treinoC.adicionarExercicio(exercicio("Rosca direta com barra", "Bíceps", false), 60, null)
                .adicionarSerie(TRABALHO, 8, 10, 20.0, 1)
                .adicionarSerie(TRABALHO, 8, 10, 20.0, 1);
        treinoC.adicionarExercicio(exercicio("Rosca martelo", "Bíceps", true), 60, null)
                .adicionarSerie(TRABALHO, 10, 12, 10.0, 1)
                .adicionarSerie(TRABALHO, 10, 12, 10.0, 1);

        rotinaRepository.save(rotina); // salva os treinos, exercícios e séries junto (cascade)

        // Sessões antigas: o B há 7 dias (pra ter "última vez") e o A há 2 dias (o último feito)
        Sessao sessaoB = new Sessao(aluno, treinoB, hoje.minusDays(7), noFimDaTarde(hoje.minusDays(7)), null);
        registrar(sessaoB, supino, 40, 9, 10);
        registrar(sessaoB, crucifixo, 12, 12, 11, 10);
        registrarComoPrevisto(sessaoB, triceps);
        sessaoB.registrarDor(0, Set.of(), null);
        sessaoRepository.save(sessaoB);

        Sessao sessaoA = new Sessao(aluno, treinoA, hoje.minusDays(2), noFimDaTarde(hoje.minusDays(2)),
                "Leg press estava ocupado, fiz por último.");
        treinoA.getExercicios().forEach(exercicio -> registrarComoPrevisto(sessaoA, exercicio));
        sessaoA.adicionarCardio(new Cardio(TipoCardio.ESTEIRA, 15, 6.0, 2.0, null, null));
        sessaoA.registrarDor(0, Set.of(), null);
        sessaoRepository.save(sessaoA);

        log.info("Dados de exemplo criados: uma rotina e duas sessões para {}.", aluno.getLogin());
    }

    private Optional<Usuario> buscar(UsuariosConfigurados.Conta conta) {
        if (conta == null || !conta.configurada()) {
            return Optional.empty();
        }
        return usuarioRepository.findByLogin(Usuario.normalizarLogin(conta.login()));
    }

    /** Reaproveita o exercício do catálogo se já existir um com esse nome (o nome é único). */
    private Exercicio exercicio(String nome, String grupoMuscular, boolean cargaPorHalter) {
        return exercicioRepository.findByNome(nome)
                .orElseGet(() -> exercicioRepository.save(new Exercicio(nome, grupoMuscular, cargaPorHalter)));
    }

    private Instant noFimDaTarde(LocalDate data) {
        return data.atTime(19, 0).atZone(clock.getZone()).toInstant();
    }

    /** Aquecimento como previsto; séries de trabalho com a carga e as repetições dadas. */
    private static void registrar(Sessao sessao, ExercicioTreino exercicio, double carga, int... repsDeTrabalho) {
        int i = 0;
        for (SeriePrevista serie : exercicio.getSeries()) {
            if (serie.getTipo() == AQUECIMENTO) {
                sessao.registrarSerie(serie, serie.getCarga(), serie.getRepsMax(), null);
            } else {
                sessao.registrarSerie(serie, carga, repsDeTrabalho[i++], 1);
            }
        }
    }

    private static void registrarComoPrevisto(Sessao sessao, ExercicioTreino exercicio) {
        for (SeriePrevista serie : exercicio.getSeries()) {
            sessao.registrarSerie(serie, serie.getCarga(), serie.getRepsMax(), serie.getSobraAlvo());
        }
    }
}
