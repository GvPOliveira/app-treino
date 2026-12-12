package io.github.gvpoliveira.apptreino;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan // registra os records com @ConfigurationProperties (ex.: UsuariosConfigurados)
public class AppTreinoApplication {

    public static void main(String[] args) {
        SpringApplication.run(AppTreinoApplication.class, args);
    }
}
