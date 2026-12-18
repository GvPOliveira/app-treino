package io.github.gvpoliveira.apptreino.service;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

/** O tempo de um exercício por tempo, como aparece no PDF. */
class RelatorioDeEvolucaoTest {

    @ParameterizedTest(name = "{0} s = {1}")
    @CsvSource({"45, 45 s", "60, 1 min", "90, 1 min 30 s", "125, 2 min 5 s"})
    void escreveOTempoEmSegundosOuMinutos(int segundos, String esperado) {
        assertThat(RelatorioDeEvolucao.tempo(segundos)).isEqualTo(esperado);
    }
}
