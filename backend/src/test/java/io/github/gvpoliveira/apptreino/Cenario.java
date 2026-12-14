package io.github.gvpoliveira.apptreino;

import io.github.gvpoliveira.apptreino.model.Cardio;
import io.github.gvpoliveira.apptreino.model.Exercicio;
import io.github.gvpoliveira.apptreino.model.ExercicioTreino;
import io.github.gvpoliveira.apptreino.model.Rotina;
import io.github.gvpoliveira.apptreino.model.SeriePrevista;
import io.github.gvpoliveira.apptreino.model.Sessao;
import io.github.gvpoliveira.apptreino.model.Treino;
import io.github.gvpoliveira.apptreino.model.Usuario;
import io.github.gvpoliveira.apptreino.model.enums.Dificuldade;
import io.github.gvpoliveira.apptreino.model.enums.LocalDor;
import io.github.gvpoliveira.apptreino.model.enums.Objetivo;
import io.github.gvpoliveira.apptreino.model.enums.Perfil;
import io.github.gvpoliveira.apptreino.model.enums.TipoDivisao;
import io.github.gvpoliveira.apptreino.repository.ExercicioRepository;
import io.github.gvpoliveira.apptreino.repository.RotinaRepository;
import io.github.gvpoliveira.apptreino.repository.SessaoRepository;
import io.github.gvpoliveira.apptreino.repository.UsuarioRepository;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Set;

import static io.github.gvpoliveira.apptreino.model.enums.TipoSerie.AQUECIMENTO;
import static io.github.gvpoliveira.apptreino.model.enums.TipoSerie.TRABALHO;

/**
 * Monta os dados de cada teste direto no banco: usuários, rotinas e treinos já feitos.
 * <p>
 * A rotina de teste é sempre a mesma, pequena e fácil de conferir:
 * <ul>
 *   <li>A: Agachamento (1 aquecimento 20 kg + 2 de trabalho 50 kg, 8 a 10);</li>
 *   <li>B: Supino (2 de trabalho 40 kg, 8 a 10) e Crucifixo por halter (1 de trabalho 12 kg, 10 a 12);</li>
 *   <li>C: Remada (2 de trabalho 40 kg, 10 a 12).</li>
 * </ul>
 */
public class Cenario {

    public static final String SENHA = "senha-de-teste";

    private final UsuarioRepository usuarioRepository;
    private final ExercicioRepository exercicioRepository;
    private final RotinaRepository rotinaRepository;
    private final SessaoRepository sessaoRepository;
    private final PasswordEncoder passwordEncoder;

    public Cenario(UsuarioRepository usuarioRepository, ExercicioRepository exercicioRepository,
                   RotinaRepository rotinaRepository, SessaoRepository sessaoRepository,
                   PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.exercicioRepository = exercicioRepository;
        this.rotinaRepository = rotinaRepository;
        this.sessaoRepository = sessaoRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public Usuario professora() {
        return professora("Ana", "ana");
    }

    public Usuario professora(String nome, String login) {
        return usuarioRepository.save(
                new Usuario(nome, login, passwordEncoder.encode(SENHA), Set.of(Perfil.PROFESSOR)));
    }

    public Usuario aluno(String nome, String login, Usuario professora) {
        Usuario aluno = new Usuario(nome, login, passwordEncoder.encode(SENHA), Set.of(Perfil.ALUNO));
        aluno.vincularProfessor(professora);
        return usuarioRepository.save(aluno);
    }

    /** Rotina SEQUENCIA (A, B, C em qualquer dia), começou há 30 dias. */
    public Rotina rotinaEmSequencia(Usuario aluno, Usuario professora, LocalDate hoje) {
        return rotina(aluno, professora, TipoDivisao.SEQUENCIA, hoje.minusDays(30), null, null, null);
    }

    /** Rotina DIA_DA_SEMANA: A na segunda, B na quarta e C na sexta. */
    public Rotina rotinaPorDiaDaSemana(Usuario aluno, Usuario professora, LocalDate inicio) {
        return rotina(aluno, professora, TipoDivisao.DIA_DA_SEMANA, inicio,
                DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY);
    }

    /** Registra o treino como previsto: carga prevista e o máximo de repetições em todas as séries. */
    public Sessao treinou(Usuario aluno, Treino treino, LocalDate data) {
        Sessao sessao = novaSessao(aluno, treino, data);
        for (ExercicioTreino exercicio : treino.getExercicios()) {
            for (SeriePrevista serie : exercicio.getSeries()) {
                sessao.registrarSerie(serie, serie.getCarga(), serie.getRepsMax(), serie.getSobraAlvo());
            }
        }
        return sessaoRepository.save(sessao);
    }

    /** Registra o treino com a carga e as repetições dadas nas séries de trabalho (aquecimento como previsto). */
    public Sessao treinou(Usuario aluno, Treino treino, LocalDate data, double carga, int... repsDeTrabalho) {
        Sessao sessao = novaSessao(aluno, treino, data);
        int i = 0;
        for (ExercicioTreino exercicio : treino.getExercicios()) {
            for (SeriePrevista serie : exercicio.getSeries()) {
                if (serie.getTipo() == AQUECIMENTO) {
                    sessao.registrarSerie(serie, serie.getCarga(), serie.getRepsMax(), null);
                } else {
                    sessao.registrarSerie(serie, carga, repsDeTrabalho[i++], 1);
                }
            }
        }
        return sessaoRepository.save(sessao);
    }

    /** Registra o treino como previsto, com a dor relatada no fim. */
    public Sessao treinouComDor(Usuario aluno, Treino treino, LocalDate data, int nivel, LocalDor... locais) {
        Sessao sessao = treinou(aluno, treino, data);
        sessao.registrarDor(nivel, Set.of(locais), null);
        return sessaoRepository.save(sessao);
    }

    /** Registra o treino como previsto, com cardio. */
    public Sessao treinouComCardio(Usuario aluno, Treino treino, LocalDate data, Cardio... cardios) {
        Sessao sessao = treinou(aluno, treino, data);
        for (Cardio cardio : cardios) {
            sessao.adicionarCardio(cardio);
        }
        return sessaoRepository.save(sessao);
    }

    private static Sessao novaSessao(Usuario aluno, Treino treino, LocalDate data) {
        return new Sessao(aluno, treino, data, data.atTime(18, 0).toInstant(ZoneOffset.ofHours(-3)), null);
    }

    private Rotina rotina(Usuario aluno, Usuario professora, TipoDivisao tipo, LocalDate inicio,
                          DayOfWeek diaA, DayOfWeek diaB, DayOfWeek diaC) {
        Rotina rotina = new Rotina(aluno, professora, "Rotina de teste", Objetivo.HIPERTROFIA, Dificuldade.INICIANTE,
                tipo, 3, "Descanse 1 minuto.", inicio);

        rotina.adicionarTreino("A", "Treino A: pernas", diaA)
                .adicionarExercicio(exercicio("Agachamento", false), 120, null)
                .adicionarSerie(AQUECIMENTO, 10, 12, 20.0, null)
                .adicionarSerie(TRABALHO, 8, 10, 50.0, 2)
                .adicionarSerie(TRABALHO, 8, 10, 50.0, 2);

        Treino treinoB = rotina.adicionarTreino("B", "Treino B: peito", diaB);
        treinoB.adicionarExercicio(exercicio("Supino", false), 90, "Sobe 2 kg se bater 10")
                .adicionarSerie(TRABALHO, 8, 10, 40.0, 2)
                .adicionarSerie(TRABALHO, 8, 10, 40.0, 2);
        treinoB.adicionarExercicio(exercicio("Crucifixo", true), 60, null)
                .adicionarSerie(TRABALHO, 10, 12, 12.0, null);

        rotina.adicionarTreino("C", "Treino C: costas", diaC)
                .adicionarExercicio(exercicio("Remada", false), 90, null)
                .adicionarSerie(TRABALHO, 10, 12, 40.0, 2)
                .adicionarSerie(TRABALHO, 10, 12, 40.0, 2);

        return rotinaRepository.save(rotina);
    }

    /** Reaproveita o exercício do catálogo se ele já existir (o nome é único no banco). */
    private Exercicio exercicio(String nome, boolean cargaPorHalter) {
        return exercicioRepository.findAll().stream()
                .filter(exercicio -> exercicio.getNome().equals(nome))
                .findFirst()
                .orElseGet(() -> exercicioRepository.save(new Exercicio(nome, "Grupo", cargaPorHalter)));
    }
}
