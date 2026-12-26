package io.github.betobelch.turno.regras.dominio;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;

/** Horário de um modelo de turno. Fim menor ou igual ao início quer dizer que termina no dia seguinte. */
public record HorarioTurno(String id, LocalTime inicio, LocalTime fim, int intervaloMinutos) {

    public boolean atravessaMeiaNoite() {
        return !fim.isAfter(inicio);
    }

    /** O turno no tempo real do fuso: numa noite em que o relógio muda, a duração muda junto. */
    public Intervalo em(LocalDate data, ZoneId fuso) {
        return Intervalo.entre(
                data.atTime(inicio), data.plusDays(atravessaMeiaNoite() ? 1 : 0).atTime(fim), fuso);
    }

    public long minutosTrabalhados(LocalDate data, ZoneId fuso) {
        return em(data, fuso).duracao() - intervaloMinutos;
    }
}
