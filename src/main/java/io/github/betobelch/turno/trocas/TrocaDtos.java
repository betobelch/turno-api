package io.github.betobelch.turno.trocas;

import io.github.betobelch.turno.escala.EscalaDtos.AtribuicaoDto;
import io.github.betobelch.turno.trocas.dominio.EstadoTroca;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

final class TrocaDtos {

    private TrocaDtos() {}

    @Schema(name = "NewSwap")
    record NovaTroca(@NotNull TipoTroca type, @NotBlank String assignmentId, String colleagueAssignmentId) {}

    @Schema(name = "SwapRequest")
    record TrocaDto(
            String id,
            TipoTroca type,
            String requesterId,
            AtribuicaoDto assignment,
            String colleagueId,
            AtribuicaoDto colleagueAssignment,
            EstadoTroca status,
            Instant createdAt) {

        static TrocaDto de(PedidoTroca t) {
            return new TrocaDto(
                    t.getId(),
                    t.getTipo(),
                    t.getSolicitanteId(),
                    AtribuicaoDto.de(t.getTurno().alocacao()),
                    t.getColegaId(),
                    t.getTurnoDoColega() == null
                            ? null
                            : AtribuicaoDto.de(t.getTurnoDoColega().alocacao()),
                    t.getEstado(),
                    t.getCriadaEm());
        }
    }
}
