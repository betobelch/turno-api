package io.github.betobelch.turno.escala;

import com.fasterxml.jackson.annotation.JsonValue;

public enum EstadoEscala {
    RASCUNHO("draft"),
    PUBLICADA("published"),
    FECHADA("closed");

    private final String codigo;

    EstadoEscala(String codigo) {
        this.codigo = codigo;
    }

    @JsonValue
    public String codigo() {
        return codigo;
    }
}
