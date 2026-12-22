package io.github.gvpoliveira.apptreino.service;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/** Números e tempos como aparecem no PDF. */
class RelatorioDeEvolucaoTest {

    @ParameterizedTest(name = "{0} = {1}")
    @CsvSource(delimiter = ';', value = {"22; 22", "22.5; 22,5", "31.25; 31,25", "80.35; 80,35", "2.1999999; 2,2"})
    void escreveAteDuasCasasSemArredondarACarga(double valor, String esperado) {
        assertThat(RelatorioDeEvolucao.numero(valor)).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "{0} s = {1}")
    @CsvSource({"45, 45 s", "60, 1 min", "90, 1 min 30 s", "125, 2 min 5 s"})
    void escreveOTempoEmSegundosOuMinutos(int segundos, String esperado) {
        assertThat(RelatorioDeEvolucao.tempo(segundos)).isEqualTo(esperado);
    }

    @ParameterizedTest(name = "{0} s = {1}")
    @CsvSource({"357, 5:57", "360, 6:00", "1500, 25:00", "3725, 1:02:05"})
    void escreveOTempoDaCorridaEOPaceComoNoRelogio(int segundos, String esperado) {
        assertThat(RelatorioDeEvolucao.relogio(segundos)).isEqualTo(esperado);
    }
}
