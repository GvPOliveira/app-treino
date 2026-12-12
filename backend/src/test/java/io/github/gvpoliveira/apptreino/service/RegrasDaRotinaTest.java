package io.github.gvpoliveira.apptreino.service;

import io.github.gvpoliveira.apptreino.dto.InicioAlunoResponse.Dia;
import io.github.gvpoliveira.apptreino.model.Rotina;
import io.github.gvpoliveira.apptreino.model.Treino;
import io.github.gvpoliveira.apptreino.model.enums.Dificuldade;
import io.github.gvpoliveira.apptreino.model.enums.Objetivo;
import io.github.gvpoliveira.apptreino.model.enums.StatusDia;
import io.github.gvpoliveira.apptreino.model.enums.TipoDivisao;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static io.github.gvpoliveira.apptreino.model.enums.StatusDia.FALTOU;
import static io.github.gvpoliveira.apptreino.model.enums.StatusDia.HOJE;
import static io.github.gvpoliveira.apptreino.model.enums.StatusDia.PREVISTO;
import static io.github.gvpoliveira.apptreino.model.enums.StatusDia.SEM_TREINO;
import static io.github.gvpoliveira.apptreino.model.enums.StatusDia.TREINOU;
import static java.time.DayOfWeek.FRIDAY;
import static java.time.DayOfWeek.MONDAY;
import static java.time.DayOfWeek.WEDNESDAY;
import static org.assertj.core.api.Assertions.assertThat;

/** Teste unitário puro: sem Spring e sem banco, roda em milissegundos. */
class RegrasDaRotinaTest {

    // Semana de 07/12/2026 (segunda) a 13/12/2026 (domingo)
    private static final LocalDate SEGUNDA = LocalDate.of(2026, 12, 7);
    private static final LocalDate QUARTA = LocalDate.of(2026, 12, 9);
    private static final LocalDate QUINTA = LocalDate.of(2026, 12, 10);
    private static final LocalDate SABADO = LocalDate.of(2026, 12, 12);

    private static List<Treino> treinosABC(DayOfWeek diaA, DayOfWeek diaB, DayOfWeek diaC) {
        Rotina rotina = new Rotina(null, null, "Rotina", Objetivo.HIPERTROFIA, Dificuldade.INICIANTE,
                TipoDivisao.SEQUENCIA, 3, null, SEGUNDA.minusDays(30));
        rotina.adicionarTreino("A", "Treino A", diaA);
        rotina.adicionarTreino("B", "Treino B", diaB);
        rotina.adicionarTreino("C", "Treino C", diaC);
        return rotina.getTreinos();
    }

    private static List<StatusDia> status(List<Dia> dias) {
        return dias.stream().map(Dia::status).toList();
    }

    @Nested
    class ProximoDaSequencia {

        private final List<Treino> treinos = treinosABC(null, null, null);

        @Test
        void semNenhumTreinoFeitoComecaPeloPrimeiro() {
            assertThat(RegrasDaRotina.proximoDaSequencia(treinos, Optional.empty()).getLetra()).isEqualTo("A");
        }

        @Test
        void depoisDoUltimoFeitoVemOSeguinte() {
            Treino ultimoFeito = treinos.get(0);
            assertThat(RegrasDaRotina.proximoDaSequencia(treinos, Optional.of(ultimoFeito)).getLetra())
                    .isEqualTo("B");
        }

        @Test
        void depoisDoUltimoDaListaVoltaProPrimeiro() {
            Treino ultimoFeito = treinos.get(2);
            assertThat(RegrasDaRotina.proximoDaSequencia(treinos, Optional.of(ultimoFeito)).getLetra())
                    .isEqualTo("A");
        }
    }

    @Nested
    class ProximoPorDiaDaSemana {

        private final List<Treino> treinos = treinosABC(MONDAY, WEDNESDAY, FRIDAY);

        @Test
        void hojeTemTreinoEAindaNaoTreinou() {
            assertThat(RegrasDaRotina.proximoPorDiaDaSemana(treinos, QUARTA, false).getLetra()).isEqualTo("B");
        }

        @Test
        void jaTreinouHojeEntaoEODoProximoDiaComTreino() {
            assertThat(RegrasDaRotina.proximoPorDiaDaSemana(treinos, QUARTA, true).getLetra()).isEqualTo("C");
        }

        @Test
        void hojeNaoTemTreinoEntaoEODoProximoDiaComTreino() {
            assertThat(RegrasDaRotina.proximoPorDiaDaSemana(treinos, QUINTA, false).getLetra()).isEqualTo("C");
        }

        @Test
        void noFimDeSemanaVaiProTreinoDeSegunda() {
            assertThat(RegrasDaRotina.proximoPorDiaDaSemana(treinos, SABADO, false).getLetra()).isEqualTo("A");
        }

        @Test
        void semNenhumDiaMarcadoUsaOPrimeiro() {
            List<Treino> semDias = treinosABC(null, null, null);
            assertThat(RegrasDaRotina.proximoPorDiaDaSemana(semDias, QUINTA, false).getLetra()).isEqualTo("A");
        }
    }

    @Nested
    class DiasDaSemana {

        @Test
        void sempreSeteDiasDeSegundaADomingo() {
            List<Dia> dias = RegrasDaRotina.diasDaSemana(TipoDivisao.SEQUENCIA, Set.of(), Set.of(), QUINTA, SEGUNDA);

            assertThat(dias).hasSize(7);
            assertThat(dias.getFirst().data()).isEqualTo(SEGUNDA);
            assertThat(dias.getLast().data()).isEqualTo(LocalDate.of(2026, 12, 13));
        }

        @Test
        void naSequenciaNaoExisteFaltaNemPrevisto() {
            List<Dia> dias = RegrasDaRotina.diasDaSemana(TipoDivisao.SEQUENCIA, Set.of(), Set.of(SEGUNDA), QUINTA,
                    SEGUNDA.minusDays(30));

            assertThat(status(dias))
                    .containsExactly(TREINOU, SEM_TREINO, SEM_TREINO, HOJE, SEM_TREINO, SEM_TREINO, SEM_TREINO);
        }

        @Test
        void porDiaDaSemanaMarcaFaltaNoPassadoEPrevistoNoFuturo() {
            List<Dia> dias = RegrasDaRotina.diasDaSemana(TipoDivisao.DIA_DA_SEMANA, Set.of(MONDAY, WEDNESDAY, FRIDAY),
                    Set.of(SEGUNDA), QUINTA, SEGUNDA.minusDays(30));

            assertThat(status(dias))
                    .containsExactly(TREINOU, SEM_TREINO, FALTOU, HOJE, PREVISTO, SEM_TREINO, SEM_TREINO);
        }

        @Test
        void diaAntesDoInicioDaRotinaNaoContaComoFalta() {
            List<Dia> dias = RegrasDaRotina.diasDaSemana(TipoDivisao.DIA_DA_SEMANA, Set.of(MONDAY, WEDNESDAY),
                    Set.of(), QUINTA, QUARTA);

            assertThat(dias.get(0).status()).isEqualTo(SEM_TREINO); // segunda, antes do início
            assertThat(dias.get(2).status()).isEqualTo(FALTOU);     // quarta, dia do início
        }

        @Test
        void quemTreinouHojeApareceComoTreinou() {
            List<Dia> dias = RegrasDaRotina.diasDaSemana(TipoDivisao.SEQUENCIA, Set.of(), Set.of(QUINTA), QUINTA,
                    SEGUNDA);

            assertThat(dias.get(3).status()).isEqualTo(TREINOU);
        }
    }
}
