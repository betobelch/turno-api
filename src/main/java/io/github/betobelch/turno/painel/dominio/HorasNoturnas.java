package io.github.betobelch.turno.painel.dominio;

import io.github.betobelch.turno.regras.dominio.HorarioTurno;
import io.github.betobelch.turno.regras.dominio.Intervalo;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.stream.LongStream;

/** Faixa contada como noturna em uma unidade. Conta o tempo de relógio; o intervalo não é descontado. */
public record HorasNoturnas(LocalTime inicio, LocalTime fim) {

    public long minutos(LocalDate data, HorarioTurno turno, ZoneId fuso) {
        Intervalo trabalho = turno.em(data, fuso);
        HorarioTurno noite = new HorarioTurno("noite", inicio, fim, 0);
        // A noite que começou na véspera também pode cobrir a madrugada do turno.
        return LongStream.rangeClosed(-1, 1)
                .map(dia -> noite.em(data.plusDays(dia), fuso).minutosEmComum(trabalho))
                .sum();
    }
}
