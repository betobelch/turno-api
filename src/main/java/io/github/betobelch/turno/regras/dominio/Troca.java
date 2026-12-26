package io.github.betobelch.turno.regras.dominio;

import java.util.Collection;
import java.util.List;

/**
 * Turnos que mudam de dono. Dia, horário e posto continuam iguais.
 *
 * @param turnoDoColegaId nulo quando o turno foi oferecido, sem nada em volta
 */
public record Troca(String solicitanteId, String turnoId, String colegaId, String turnoDoColegaId) {

    public List<Alocacao> aplicar(Collection<Alocacao> alocacoes) {
        return alocacoes.stream()
                .map(a -> {
                    if (a.id().equals(turnoId)) {
                        return a.para(colegaId);
                    }
                    return a.id().equals(turnoDoColegaId) ? a.para(solicitanteId) : a;
                })
                .toList();
    }
}
