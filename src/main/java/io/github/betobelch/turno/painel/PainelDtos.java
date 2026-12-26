package io.github.betobelch.turno.painel;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

final class PainelDtos {

    private PainelDtos() {}

    /**
     * @param now instante do servidor, com o deslocamento do fuso da operação
     * @param nextStart quando entra a próxima turma; nulo se não há ninguém nas próximas 24 horas
     */
    @Schema(name = "Today")
    record PainelDto(
            OffsetDateTime now,
            String timeZone,
            LocalDate date,
            List<PresencaDto> working,
            OffsetDateTime nextStart,
            List<PresencaDto> next,
            List<FaltaDto> gaps) {}

    @Schema(name = "Presence")
    record PresencaDto(
            String assignmentId,
            String employeeId,
            String employeeName,
            String postName,
            String shiftName,
            OffsetDateTime start,
            OffsetDateTime end) {}

    @Schema(name = "CoverageGap")
    record FaltaDto(String shiftId, String shiftName, String postId, String postName, int needed, int scheduled) {}

    /** @param nightMinutes tempo de relógio na faixa noturna da unidade; o intervalo não é descontado */
    @Schema(name = "HoursRow")
    record HorasDto(
            String employeeId,
            String employeeName,
            String role,
            String sectorId,
            String sectorName,
            int shifts,
            long workedMinutes,
            long nightMinutes) {}
}
