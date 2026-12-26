package io.github.betobelch.turno.trocas;

import io.github.betobelch.turno.regras.dominio.Alocacao;
import jakarta.persistence.Embeddable;
import java.time.LocalDate;

/** O turno como estava quando o pedido foi feito. */
@Embeddable
public record TurnoGuardado(String id, String funcionarioId, LocalDate data, String modeloId, String postoId) {

    public static TurnoGuardado de(Alocacao a) {
        return new TurnoGuardado(a.id(), a.funcionarioId(), a.data(), a.turnoId(), a.postoId());
    }

    Alocacao alocacao() {
        return new Alocacao(id, funcionarioId, data, modeloId, postoId);
    }
}
