package io.github.betobelch.turno.regras.dominio;

import java.time.LocalDate;

/** Um turno atribuído já com o horário e o intervalo no tempo real. */
record ItemDaLinha(Alocacao alocacao, HorarioTurno turno, Intervalo intervalo) {

    LocalDate data() {
        return alocacao.data();
    }

    long inicio() {
        return intervalo.inicio();
    }

    long fim() {
        return intervalo.fim();
    }
}
