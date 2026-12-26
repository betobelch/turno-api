package io.github.betobelch.turno.regras.dominio;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** Trecho de tempo em minutos desde 1970-01-01T00:00Z. O fim não faz parte dele. */
public record Intervalo(long inicio, long fim) {

    public static Intervalo entre(LocalDateTime inicio, LocalDateTime fim, ZoneId fuso) {
        return new Intervalo(minuto(inicio, fuso), minuto(fim, fuso));
    }

    /** Do começo do primeiro dia ao fim do último. */
    public static Intervalo dias(LocalDate primeiro, LocalDate ultimo, ZoneId fuso) {
        return entre(primeiro.atStartOfDay(), ultimo.plusDays(1).atStartOfDay(), fuso);
    }

    private static long minuto(LocalDateTime momento, ZoneId fuso) {
        return Math.floorDiv(momento.atZone(fuso).toEpochSecond(), 60L);
    }

    public long duracao() {
        return fim - inicio;
    }

    public long minutosEmComum(Intervalo outro) {
        return Math.max(0, Math.min(fim, outro.fim) - Math.max(inicio, outro.inicio));
    }
}
