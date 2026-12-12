package io.github.gvpoliveira.apptreino.security;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;

/** Regras do bloqueio no tempo, com um relógio que o teste avança. */
class LimiteDeTentativasTest {

    /** Relógio que só anda quando o teste manda. */
    static class RelogioManual extends Clock {
        Instant agora = Instant.parse("2026-12-10T13:00:00Z");

        void avancar(Duration tempo) { agora = agora.plus(tempo); }

        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return agora; }
    }

    private final RelogioManual relogio = new RelogioManual();
    private final LimiteDeTentativas limite = new LimiteDeTentativas(relogio);

    private void errar(int vezes) {
        for (int i = 0; i < vezes; i++) limite.registrarFalha("beto");
    }

    @Test
    void quatroFalhasAindaNaoBloqueiam() {
        errar(4);
        assertThat(limite.bloqueioRestante("beto")).isEmpty();
    }

    @Test
    void bloqueioDuraQuinzeMinutosDesdeAUltimaFalha() {
        errar(5);
        relogio.avancar(Duration.ofMinutes(14));
        assertThat(limite.bloqueioRestante("beto")).contains(Duration.ofMinutes(1));
        relogio.avancar(Duration.ofMinutes(1).plusSeconds(1));
        assertThat(limite.bloqueioRestante("beto")).isEmpty();
    }

    @Test
    void falhasAntigasNaoContam() {
        errar(4);
        relogio.avancar(Duration.ofMinutes(16));
        errar(1);
        assertThat(limite.bloqueioRestante("beto")).isEmpty();
    }

    @Test
    void contaPorLoginNormalizado() {
        errar(5);
        assertThat(limite.bloqueioRestante(" BETO ")).isPresent();
        assertThat(limite.bloqueioRestante("outra")).isEmpty();
    }
}
