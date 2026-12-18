package io.github.gvpoliveira.apptreino.service;

import io.github.gvpoliveira.apptreino.dto.CorridasResponse.Alerta;
import io.github.gvpoliveira.apptreino.dto.CorridasResponse.ResumoDaSemana;
import io.github.gvpoliveira.apptreino.model.Corrida;
import io.github.gvpoliveira.apptreino.model.enums.LocalCorrida;
import io.github.gvpoliveira.apptreino.model.enums.LocalDor;
import io.github.gvpoliveira.apptreino.model.enums.TipoCorrida;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/** As contas da página de corrida, sem banco. HOJE é quinta, 10/12/2026 (semana de 07/12). */
class ResumoDeCorridasTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 10);

    private static Corrida corrida(LocalDate data, TipoCorrida tipo, double km, int minutos,
                                   Integer dor, Integer diaSeguinte, LocalDor... locais) {
        Corrida c = new Corrida(null, Instant.EPOCH);
        c.registrar(new Corrida.Dados(null, data, tipo, LocalCorrida.RUA, km, minutos * 60, null, dor,
                Set.of(locais), null, diaSeguinte, null));
        return c;
    }

    private static Corrida leve(LocalDate data, double km, int minutos) {
        return corrida(data, TipoCorrida.LEVE, km, minutos, null, null);
    }

    /** Como o service passa: da mais nova pra mais antiga. */
    private static List<Corrida> maisNovaPrimeiro(Corrida... corridas) {
        List<Corrida> lista = new ArrayList<>(List.of(corridas));
        lista.sort(Comparator.comparing(Corrida::getData).reversed());
        return lista;
    }

    @Test
    void semanasVaoDaPrimeiraCorridaAteAAtualComAsSemanasParadas() {
        List<ResumoDaSemana> semanas = ResumoDeCorridas.semanas(maisNovaPrimeiro(
                leve(LocalDate.of(2026, 11, 23), 4, 26),
                leve(LocalDate.of(2026, 11, 25), 4, 26),
                // semana de 30/11 sem corrida
                leve(LocalDate.of(2026, 12, 8), 5, 30),
                corrida(LocalDate.of(2026, 12, 10), TipoCorrida.LONGO, 5, 35, null, null)), HOJE);

        assertThat(semanas).extracting(ResumoDaSemana::inicio).containsExactly(
                LocalDate.of(2026, 11, 23), LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 7));
        assertThat(semanas.get(0).km()).isEqualTo(8.0);
        assertThat(semanas.get(0).variacaoPercentual()).isNull();
        assertThat(semanas.get(1).corridas()).isZero();
        assertThat(semanas.get(1).variacaoPercentual()).isEqualTo(-100);
        // Depois de uma semana parada não tem com o que comparar
        assertThat(semanas.get(2).variacaoPercentual()).isNull();
        assertThat(semanas.get(2).km()).isEqualTo(10.0);
        assertThat(semanas.get(2).duracaoSeg()).isEqualTo(65 * 60);
        assertThat(semanas.get(2).maiorDistanciaKm()).isEqualTo(5.0);
        // Só a leve entra no pace das leves: 30 min ÷ 5 km = 6:00/km (o longão, mais lento, fica de fora)
        assertThat(semanas.get(2).paceLeveSeg()).isEqualTo(360);
    }

    @Test
    void variacaoComparaOsKmComASemanaAnterior() {
        List<ResumoDaSemana> semanas = ResumoDeCorridas.semanas(maisNovaPrimeiro(
                leve(LocalDate.of(2026, 12, 1), 10, 60),
                leve(LocalDate.of(2026, 12, 8), 6.5, 40),
                leve(LocalDate.of(2026, 12, 9), 6.5, 40)), HOJE);

        assertThat(semanas.get(1).variacaoPercentual()).isEqualTo(30);
        // Pace das leves pesa pela distância: 80 min ÷ 13 km
        assertThat(semanas.get(1).paceLeveSeg()).isEqualTo(369);
    }

    @Test
    void mostraNoMaximo12Semanas() {
        List<ResumoDaSemana> semanas = ResumoDeCorridas.semanas(maisNovaPrimeiro(
                leve(LocalDate.of(2026, 6, 1), 5, 30), leve(HOJE, 5, 30)), HOJE);

        assertThat(semanas).hasSize(12);
        assertThat(semanas.getFirst().inicio()).isEqualTo(LocalDate.of(2026, 9, 21));
    }

    @Test
    void semCorridaNaoTemSemanaNemAlerta() {
        assertThat(ResumoDeCorridas.semanas(List.of(), HOJE)).isEmpty();
        assertThat(ResumoDeCorridas.alertas(List.of(), List.of(), HOJE)).isEmpty();
    }

    private static List<Alerta> alertas(Corrida... corridas) {
        List<Corrida> lista = maisNovaPrimeiro(corridas);
        return ResumoDeCorridas.alertas(lista, ResumoDeCorridas.semanas(lista, HOJE), HOJE);
    }

    @Test
    void dorAte3ENormalNoDiaSeguinteNaoAvisa() {
        assertThat(alertas(corrida(HOJE.minusDays(1), TipoCorrida.LEVE, 5, 30, 3, 2, LocalDor.TORNOZELO))).isEmpty();
    }

    @Test
    void dorAcimaDe3AvisaComOLocal() {
        assertThat(alertas(corrida(HOJE.minusDays(1), TipoCorrida.LEVE, 5, 30, 4, null, LocalDor.TORNOZELO, LocalDor.JOELHO)))
                .extracting(Alerta::tipo, Alerta::mensagem)
                .containsExactly(tuple("DOR_ALTA",
                        "Dor 4/10 (tornozelo e joelho) na corrida de 09/12. "
                                + "Acima de 3, a regra da dor é voltar ao volume da semana anterior."));
    }

    @Test
    void dorPiorNoDiaSeguinteAvisaMesmoAbaixoDe3() {
        assertThat(alertas(corrida(HOJE.minusDays(2), TipoCorrida.LEVE, 5, 30, 1, 2)))
                .extracting(Alerta::tipo).containsExactly("DOR_DIA_SEGUINTE");
    }

    @Test
    void olhaSoACorridaMaisRecenteComDorEDosUltimos14Dias() {
        // A dor alta foi antes, e a corrida mais recente veio sem dor: passou
        assertThat(alertas(
                corrida(HOJE.minusDays(3), TipoCorrida.LEVE, 5, 30, 6, null),
                corrida(HOJE.minusDays(1), TipoCorrida.LEVE, 5, 30, 0, null))).isEmpty();
        // A corrida mais recente não informou dor: vale a anterior
        assertThat(alertas(
                corrida(HOJE.minusDays(3), TipoCorrida.LEVE, 5, 30, 6, null),
                leve(HOJE.minusDays(1), 5, 30))).extracting(Alerta::tipo).containsExactly("DOR_ALTA");
        // Dor de mais de 14 dias atrás não avisa mais
        assertThat(alertas(corrida(HOJE.minusDays(14), TipoCorrida.LEVE, 5, 30, 6, null))).isEmpty();
    }

    @Test
    void dorSubindoDuasSemanasSeguidasPedeAvaliacao() {
        List<Alerta> alertas = alertas(
                corrida(LocalDate.of(2026, 11, 24), TipoCorrida.LEVE, 5, 30, 1, null),
                corrida(LocalDate.of(2026, 12, 1), TipoCorrida.LEVE, 5, 30, 2, null),
                corrida(LocalDate.of(2026, 12, 8), TipoCorrida.LEVE, 5, 30, 2, 3));

        assertThat(alertas).extracting(Alerta::tipo).containsExactly("DOR_DIA_SEGUINTE", "DOR_SUBINDO");
        assertThat(alertas.get(1).mensagem()).isEqualTo("A dor subiu duas semanas seguidas (1 → 2 → 3). "
                + "Pare de aumentar o volume e procure uma avaliação com fisioterapeuta.");
    }

    @Test
    void dorSubindoIgnoraASemanaAtualSemCorrida() {
        // Hoje é quinta e ele ainda não correu nesta semana: compara as três semanas anteriores
        List<Alerta> alertas = alertas(
                corrida(LocalDate.of(2026, 11, 17), TipoCorrida.LEVE, 5, 30, 1, null),
                corrida(LocalDate.of(2026, 11, 24), TipoCorrida.LEVE, 5, 30, 2, null),
                corrida(LocalDate.of(2026, 12, 1), TipoCorrida.LEVE, 5, 30, 3, null));

        assertThat(alertas).extracting(Alerta::tipo).containsExactly("DOR_SUBINDO");
    }
}
