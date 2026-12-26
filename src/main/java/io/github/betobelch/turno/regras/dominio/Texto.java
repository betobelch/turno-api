package io.github.betobelch.turno.regras.dominio;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

/** Datas e durações como aparecem nas mensagens. */
final class Texto {

    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM");

    private Texto() {}

    static String dia(LocalDate data) {
        return DIA.format(data);
    }

    static String horas(long minutos) {
        long resto = minutos % 60;
        return minutos / 60 + "h" + (resto == 0 ? "" : "%02d".formatted(resto));
    }
}
