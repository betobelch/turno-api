package io.github.betobelch.turno.comum;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.time.ZoneId;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** @param fuso onde as regras são calculadas; no banco, os instantes ficam em UTC */
@Validated
@ConfigurationProperties("turno")
public record Propriedades(
        @NotNull ZoneId fuso,
        List<String> corsOrigens,
        @NotNull @Valid Jwt jwt,
        Demo demo) {

    /** @param segredo chave do HMAC-SHA256, com 32 caracteres ou mais */
    public record Jwt(
            @NotNull @Size(min = 32) String segredo,
            @NotNull Duration duracao,
            @NotNull Duration renovacao) {}

    public record Demo(String senha) {}
}
