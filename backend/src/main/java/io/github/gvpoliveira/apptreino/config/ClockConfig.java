package io.github.gvpoliveira.apptreino.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class ClockConfig {

    /**
     * Relógio do app, sempre no fuso de São Paulo (o servidor pode estar em UTC).
     * <p>
     * Os services pegam "hoje" com LocalDate.now(clock), nunca LocalDate.now().
     * Assim os testes trocam este relógio por um parado numa data fixa.
     */
    @Bean
    Clock clock() {
        return Clock.system(ZoneId.of("America/Sao_Paulo"));
    }
}
