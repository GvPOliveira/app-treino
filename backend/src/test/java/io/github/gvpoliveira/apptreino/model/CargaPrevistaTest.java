package io.github.gvpoliveira.apptreino.model;

import org.junit.jupiter.api.Test;

import static io.github.gvpoliveira.apptreino.model.enums.TipoSerie.AQUECIMENTO;
import static io.github.gvpoliveira.apptreino.model.enums.TipoSerie.TRABALHO;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Teste unitário puro (sem Spring, sem banco) da carga prevista: ela acompanha a do último treino,
 * e corrigir ou excluir esse treino no histórico conserta a carga prevista.
 */
class CargaPrevistaTest {

    @Test
    void acompanhaACargaFeitaPraCimaEPraBaixo() {
        SeriePrevista serie = new SeriePrevista(null, 1, TRABALHO, 8, 10, 40.0, null);

        serie.acompanharCarga(30); // a professora chutou alto: ele usa 30
        assertThat(serie.getCarga()).isEqualTo(30.0);

        serie.acompanharCarga(32.5); // bateu o máximo da faixa e subiu
        assertThat(serie.getCarga()).isEqualTo(32.5);
    }

    @Test
    void aquecimentoESerieSemCargaNaoAcompanham() {
        SeriePrevista aquecimento = new SeriePrevista(null, 1, AQUECIMENTO, 12, 15, 20.0, null);
        SeriePrevista semCarga = new SeriePrevista(null, 2, TRABALHO, 12, 15, null, null);

        aquecimento.acompanharCarga(30);
        semCarga.acompanharCarga(10);
        aquecimento.trocarCargaDoUltimoTreino(20, 10.0);
        semCarga.trocarCargaDoUltimoTreino(10, 5.0);

        assertThat(aquecimento.getCarga()).isEqualTo(20.0);
        assertThat(semCarga.getCarga()).isNull();
    }

    @Test
    void corrigirOUltimoTreinoCorrigeACargaPrevista() {
        SeriePrevista serie = new SeriePrevista(null, 1, TRABALHO, 8, 10, 12.0, null);
        serie.acompanharCarga(120); // digitou 120 no lugar de 12

        serie.trocarCargaDoUltimoTreino(120, 12.0);

        assertThat(serie.getCarga()).isEqualTo(12.0);
    }

    @Test
    void seAProfessoraMudouACargaDepoisFicaADela() {
        SeriePrevista serie = new SeriePrevista(null, 1, TRABALHO, 8, 10, 40.0, null);
        serie.acompanharCarga(42);
        serie.editar(1, TRABALHO, 8, 10, 45.0, null); // a professora mudou pra 45 depois do treino

        serie.trocarCargaDoUltimoTreino(42, 40.0);

        assertThat(serie.getCarga()).isEqualTo(45.0);
    }

    @Test
    void naoTrocaPraNulo() {
        SeriePrevista serie = new SeriePrevista(null, 1, TRABALHO, 8, 10, 40.0, null);

        serie.trocarCargaDoUltimoTreino(40, null);

        assertThat(serie.getCarga()).isEqualTo(40.0);
    }
}
