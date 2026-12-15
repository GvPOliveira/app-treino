package io.github.gvpoliveira.apptreino.repository;

import io.github.gvpoliveira.apptreino.model.SerieFeita;
import io.github.gvpoliveira.apptreino.model.SeriePrevista;
import io.github.gvpoliveira.apptreino.model.Sessao;
import io.github.gvpoliveira.apptreino.model.enums.TipoSerie;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.Set;

public interface SessaoRepository extends JpaRepository<Sessao, Long> {

    boolean existsByAlunoIdAndData(Long alunoId, LocalDate data);

    Optional<Sessao> findByAlunoIdAndIdCliente(Long alunoId, UUID idCliente);

    /** A sessão só se for deste aluno: trocar o id na URL não abre o treino de outra pessoa. */
    Optional<Sessao> findByIdAndAlunoId(Long id, Long alunoId);

    /**
     * Uma página do histórico, do mais novo pro mais antigo. Slice (e não Page) porque a tela só
     * precisa saber se tem mais: o Page faria também um "select count(*)" a cada página.
     */
    Slice<Sessao> findByAlunoIdOrderByDataDescIdDesc(Long alunoId, Pageable pagina);

    boolean existsByTreinoId(Long treinoId);

    /**
     * Das séries previstas informadas, as que aparecem num treino registrado depois do momento
     * (data, id): a carga prevista delas veio de um treino mais novo. No mesmo dia, vale a ordem
     * em que foram registrados (o id).
     */
    @Query("""
            select distinct sf.seriePrevista.id from SerieFeita sf
            where sf.seriePrevista.id in :seriesPrevistas
              and (sf.sessao.data > :data or (sf.sessao.data = :data and sf.sessao.id > :sessaoId))
            """)
    Set<Long> buscarSeriesComTreinoDepois(Collection<Long> seriesPrevistas, LocalDate data, Long sessaoId);

    /**
     * As séries previstas desta sessão que já têm um treino mais novo. A carga prevista acompanha
     * o último treino: registrar, corrigir ou excluir esta sessão só mexe nas outras.
     * A sessão precisa estar gravada (ter id).
     */
    default Set<Long> seriesComTreinoDepois(Sessao sessao) {
        List<Long> ids = sessao.getSeries().stream()
                .map(SerieFeita::getSeriePrevista)
                .filter(Objects::nonNull) // a professora tirou a série do treino
                .map(SeriePrevista::getId)
                .toList();
        // "in ()" vazio não é SQL válido em todo banco: sem séries, nem consulta
        return ids.isEmpty() ? Set.of() : buscarSeriesComTreinoDepois(ids, sessao.getData(), sessao.getId());
    }

    /** O último treino do aluno, em qualquer rotina. */
    Optional<Sessao> findFirstByAlunoIdOrderByDataDescIdDesc(Long alunoId);

    /** Os treinos registrados mais recentes de todos os alunos da professora. */
    @Query("""
            select s from Sessao s
            where s.aluno.professor.id = :professorId
            order by s.registradaEm desc, s.id desc
            """)
    List<Sessao> buscarUltimasDosAlunos(Long professorId, Limit limite);

    @Query("""
            select new io.github.gvpoliveira.apptreino.repository.UltimaDataDoAluno(s.aluno.id, max(s.data))
            from Sessao s
            where s.aluno.professor.id = :professorId
            group by s.aluno.id
            """)
    List<UltimaDataDoAluno> buscarUltimaDataPorAluno(Long professorId);

    /** Última sessão do aluno nesta rotina (a mais recente; no mesmo dia, a registrada por último). */
    Optional<Sessao> findFirstByAlunoIdAndTreinoRotinaIdOrderByDataDescIdDesc(Long alunoId, Long rotinaId);

    @Query("""
            select distinct s.data from Sessao s
            where s.aluno.id = :alunoId
              and s.data between :inicio and :fim
            """)
    Set<LocalDate> buscarDatasComTreino(Long alunoId, LocalDate inicio, LocalDate fim);

    // "select new ..." monta o record direto na consulta, sem carregar as sessões inteiras
    @Query("""
            select new io.github.gvpoliveira.apptreino.repository.UltimaDataDoTreino(s.treino.id, max(s.data))
            from Sessao s
            where s.aluno.id = :alunoId
              and s.treino.rotina.id = :rotinaId
            group by s.treino.id
            """)
    List<UltimaDataDoTreino> buscarUltimaDataPorTreino(Long alunoId, Long rotinaId);

    /**
     * Todos os treinos do aluno, do mais antigo pro mais novo, já com as séries, o exercício de cada
     * série e o treino. O "join fetch" traz tudo numa consulta só, em vez de uma por sessão (o problema N+1).
     */
    @Query("""
            select distinct s from Sessao s
            join fetch s.treino
            left join fetch s.series sf
            left join fetch sf.exercicio
            where s.aluno.id = :alunoId
            order by s.data, s.id
            """)
    List<Sessao> buscarComSeries(Long alunoId);

    /** Sessões do aluno que têm séries do exercício (do catálogo) e do tipo pedidos, da mais recente pra mais antiga. */
    @Query("""
            select s from Sessao s
            where s.aluno.id = :alunoId
              and exists (
                  select 1 from SerieFeita sf
                  where sf.sessao = s
                    and sf.exercicio.id = :exercicioId
                    and sf.previstoTipo = :tipo)
            order by s.data desc, s.id desc
            """)
    List<Sessao> buscarComExercicio(Long alunoId, Long exercicioId, TipoSerie tipo, Limit limite);
}
