package io.github.betobelch.turno.cadastros;

import com.fasterxml.jackson.annotation.JsonValue;

/** As cores de ímã que o front-end sabe desenhar com contraste suficiente. */
public enum CorTurno {
    MOSTARDA("mustard"),
    TERRACOTA("terracotta"),
    ARDOSIA("slate"),
    MUSGO("moss"),
    AMEIXA("plum"),
    PETROLEO("teal");

    private final String codigo;

    CorTurno(String codigo) {
        this.codigo = codigo;
    }

    @JsonValue
    public String codigo() {
        return codigo;
    }
}
