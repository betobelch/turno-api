package io.github.betobelch.turno.auth;

import com.fasterxml.jackson.annotation.JsonValue;

public enum Perfil {
    ADMIN("admin"),
    GESTOR("manager"),
    FUNCIONARIO("employee");

    private final String codigo;

    Perfil(String codigo) {
        this.codigo = codigo;
    }

    @JsonValue
    public String codigo() {
        return codigo;
    }
}
