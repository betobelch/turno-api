package io.github.betobelch.turno.regras.dominio;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/** O que as regras precisam saber de um funcionário. */
public record Pessoa(
        String id,
        String setorId,
        Set<String> habilidades,
        Set<DayOfWeek> folgasFixas,
        List<PeriodoBloqueado> indisponibilidades) {

    /** Bloqueio do primeiro ao último dia, sem motivo. */
    public record PeriodoBloqueado(LocalDate de, LocalDate ate) {}
}
