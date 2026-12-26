package io.github.betobelch.turno.trocas.dominio;

import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Arrays;
import java.util.Optional;

public enum AcaoTroca {
    ACEITAR("accept"),
    DECLINAR("decline"),
    CANCELAR("cancel"),
    APROVAR("approve"),
    RECUSAR("reject");

    private final String codigo;

    AcaoTroca(String codigo) {
        this.codigo = codigo;
    }

    @JsonValue
    public String codigo() {
        return codigo;
    }

    public static Optional<AcaoTroca> de(String codigo) {
        return Arrays.stream(values()).filter(a -> a.codigo.equals(codigo)).findFirst();
    }
}
