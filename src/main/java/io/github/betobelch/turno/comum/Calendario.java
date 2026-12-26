package io.github.betobelch.turno.comum;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import org.springframework.stereotype.Component;

/** O dia de hoje no fuso da operação, e as convenções de semana do contrato. */
@Component
public class Calendario {

    private final Clock relogio;
    private final ZoneId fuso;

    public Calendario(Clock relogio, Propriedades propriedades) {
        this.relogio = relogio;
        this.fuso = propriedades.fuso();
    }

    public ZoneId fuso() {
        return fuso;
    }

    public Instant agora() {
        return relogio.instant();
    }

    public LocalDate hoje() {
        return LocalDate.ofInstant(agora(), fuso);
    }

    public static LocalDate segundaDaSemana(LocalDate data) {
        return data.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    /** No contrato, 0 é domingo e 6 é sábado. */
    public static int numeroDoDia(DayOfWeek dia) {
        return dia.getValue() % 7;
    }

    public static DayOfWeek diaDoNumero(int numero) {
        return DayOfWeek.of(numero == 0 ? 7 : numero);
    }
}
