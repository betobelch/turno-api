package io.github.betobelch.turno.comum;

import io.swagger.v3.oas.annotations.OpenAPIDefinition;
import io.swagger.v3.oas.annotations.enums.SecuritySchemeType;
import io.swagger.v3.oas.annotations.info.Info;
import io.swagger.v3.oas.annotations.info.License;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityScheme;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.HandlerTypePredicate;
import org.springframework.web.servlet.config.annotation.PathMatchConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@OpenAPIDefinition(
        info =
                @Info(
                        title = "Turno API",
                        version = "2.0.0",
                        description = "Escalas de trabalho em turnos, com motor de regras no servidor.",
                        license = @License(name = "MIT", identifier = "MIT")),
        security = @SecurityRequirement(name = "session"))
@SecurityScheme(name = "session", type = SecuritySchemeType.HTTP, scheme = "bearer", bearerFormat = "JWT")
public class ConfiguracaoWeb implements WebMvcConfigurer {

    /** Todos os controllers ficam em /api. Swagger e Actuator, não. */
    @Override
    public void configurePathMatch(PathMatchConfigurer configurador) {
        configurador.addPathPrefix("/api", HandlerTypePredicate.forBasePackage("io.github.betobelch.turno"));
    }

    @Bean
    Clock relogio() {
        return Clock.systemUTC();
    }
}
