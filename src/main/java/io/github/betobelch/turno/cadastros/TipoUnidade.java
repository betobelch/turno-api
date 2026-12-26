package io.github.betobelch.turno.cadastros;

import com.fasterxml.jackson.annotation.JsonValue;

public enum TipoUnidade {
    GARAGEM("garage"),
    HOSPITAL("hospital"),
    LOJA("store"),
    OUTRO("other");

    private final String codigo;

    TipoUnidade(String codigo) {
        this.codigo = codigo;
    }

    @JsonValue
    public String codigo() {
        return codigo;
    }
}
