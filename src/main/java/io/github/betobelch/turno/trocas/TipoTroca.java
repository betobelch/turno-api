package io.github.betobelch.turno.trocas;

import com.fasterxml.jackson.annotation.JsonValue;

public enum TipoTroca {
    /** Um turno por outro. */
    TROCA("swap"),
    /** Entrega o turno a quem aceitar. */
    OFERTA("offer");

    private final String codigo;

    TipoTroca(String codigo) {
        this.codigo = codigo;
    }

    @JsonValue
    public String codigo() {
        return codigo;
    }
}
