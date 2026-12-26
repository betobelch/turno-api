package io.github.betobelch.turno.regras.dominio;

import java.time.LocalDate;

/** Um turno de uma pessoa em um dia. O dia é aquele em que o turno começa. */
public record Alocacao(String id, String funcionarioId, LocalDate data, String turnoId, String postoId) {

    public Alocacao para(String outroFuncionarioId) {
        return new Alocacao(id, outroFuncionarioId, data, turnoId, postoId);
    }
}
