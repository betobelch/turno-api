package io.github.betobelch.turno.regras.dominio;

import com.fasterxml.jackson.annotation.JsonValue;

public enum Gravidade {
    BLOQUEIA("block"),
    ALERTA("warn");

    private final String codigo;

    Gravidade(String codigo) {
        this.codigo = codigo;
    }

    @JsonValue
    public String codigo() {
        return codigo;
    }
}
