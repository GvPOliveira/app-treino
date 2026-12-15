package io.github.gvpoliveira.apptreino.model;

import org.junit.jupiter.api.Test;

import static io.github.gvpoliveira.apptreino.model.enums.TipoSerie.AQUECIMENTO;
import static io.github.gvpoliveira.apptreino.model.enums.TipoSerie.TRABALHO;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Teste unitário puro (sem Spring, sem banco) da regra que desfaz a subida de carga
 * quando o aluno corrige ou exclui um treino do histórico.
 */
class DesfazerProgressaoTest {

    @Test
    void erroDeDigitacaoQueSubiuACargaVoltaPraCargaDeAntes() {
        SeriePrevista serie = new SeriePrevista(null, 1, TRABALHO, 8, 10, 12.0, null);
        serie.progredirCarga(120); // digitou 120 no lugar de 12

        serie.desfazerProgressao(120, 12.0);

        assertThat(serie.getCarga()).isEqualTo(12.0);
    }

    @Test
    void seAProfessoraMudouACargaDepoisFicaADela() {
        SeriePrevista serie = new SeriePrevista(null, 1, TRABALHO, 8, 10, 40.0, null);
        serie.progredirCarga(42);
        serie.editar(1, TRABALHO, 8, 10, 45.0, null); // a professora subiu pra 45 depois

        serie.desfazerProgressao(42, 40.0);

        assertThat(serie.getCarga()).isEqualTo(45.0);
    }

    @Test
    void treinoQueNaoSubiuACargaNaoMudaNada() {
        SeriePrevista serie = new SeriePrevista(null, 1, TRABALHO, 8, 10, 40.0, null);

        serie.desfazerProgressao(38, 40.0); // fez menos que o previsto: a carga não tinha subido

        assertThat(serie.getCarga()).isEqualTo(40.0);
    }

    @Test
    void aquecimentoESerieSemCargaNuncaMudam() {
        SeriePrevista aquecimento = new SeriePrevista(null, 1, AQUECIMENTO, 12, 15, 20.0, null);
        SeriePrevista semCarga = new SeriePrevista(null, 2, TRABALHO, 12, 15, null, null);

        aquecimento.desfazerProgressao(20, 10.0);
        semCarga.desfazerProgressao(10, null);

        assertThat(aquecimento.getCarga()).isEqualTo(20.0);
        assertThat(semCarga.getCarga()).isNull();
    }
}
