package io.github.betobelch.turno;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class TurnoApiApplication {

    static void main(String[] args) {
        SpringApplication.run(TurnoApiApplication.class, args);
    }
}
