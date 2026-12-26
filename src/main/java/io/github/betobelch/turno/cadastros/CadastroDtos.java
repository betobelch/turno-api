package io.github.betobelch.turno.cadastros;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.github.betobelch.turno.regras.dominio.Gravidade;
import io.github.betobelch.turno.regras.dominio.RegraId;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** Os cadastros como aparecem no contrato. O id do corpo é ignorado: vale o da rota. */
public final class CadastroDtos {

    private static final int MAX_NOME = 120;

    private CadastroDtos() {}

    @Schema(name = "Unit")
    public record UnidadeDto(
            String id,
            @NotBlank @Size(max = MAX_NOME) String name,
            @NotNull TipoUnidade kind,
            @NotBlank @Size(max = MAX_NOME) String city,

            @NotNull @JsonFormat(pattern = "HH:mm") @Schema(type = "string", example = "22:00")
            LocalTime nightStart,

            @NotNull @JsonFormat(pattern = "HH:mm") @Schema(type = "string", example = "05:00")
            LocalTime nightEnd) {}

    @Schema(name = "Sector")
    public record SetorDto(
            String id,
            @NotBlank @Size(max = MAX_NOME) String name,
            @NotBlank String unitId) {}

    @Schema(name = "Skill")
    public record HabilidadeDto(
            String id, @NotBlank @Size(max = MAX_NOME) String name) {}

    @Schema(name = "Post")
    public record PostoDto(
            String id,
            @NotBlank @Size(max = MAX_NOME) String name,
            @NotBlank String sectorId,
            @NotNull List<@NotBlank String> requiredSkillIds) {}

    @Schema(name = "ShiftTemplate")
    public record ModeloTurnoDto(
            String id,
            @NotBlank @Size(max = MAX_NOME) String name,
            @NotBlank @Size(max = 3) String code,

            @NotNull @JsonFormat(pattern = "HH:mm") @Schema(type = "string", example = "22:00")
            LocalTime start,

            @NotNull
            @JsonFormat(pattern = "HH:mm")
            @Schema(
                    type = "string",
                    example = "06:00",
                    description = "Menor ou igual ao início: o turno termina no dia seguinte")
            LocalTime end,

            @NotNull @Min(0) Integer breakMinutes,
            @NotNull CorTurno color) {

        @AssertTrue(message = "o intervalo precisa ser menor que o turno")
        @Schema(hidden = true)
        boolean isIntervaloCabe() {
            if (start == null || end == null || breakMinutes == null) {
                return true;
            }
            long duracao = Duration.between(start, end).toMinutes();
            return breakMinutes
                    < (duracao > 0 ? duracao : duracao + Duration.ofDays(1).toMinutes());
        }
    }

    @Schema(name = "Unavailability", description = "Período bloqueado. O motivo não é aceito nem guardado.")
    public record IndisponibilidadeDto(
            @NotBlank @Size(max = 64) String id,
            @NotNull LocalDate from,
            @NotNull LocalDate to) {

        @AssertTrue(message = "o fim não pode vir antes do início")
        @Schema(hidden = true)
        boolean isEmOrdem() {
            return from == null || to == null || !to.isBefore(from);
        }
    }

    @Schema(name = "Employee")
    public record FuncionarioDto(
            String id,
            @NotBlank @Size(max = MAX_NOME) String name,
            @NotBlank @Size(max = MAX_NOME) String role,
            @NotBlank String sectorId,
            @NotBlank String defaultPostId,
            @NotNull @Min(0) @Max(168) BigDecimal weeklyHours,
            @NotNull List<@NotBlank String> skillIds,
            @NotNull List<@NotNull @Min(0) @Max(6) Integer> fixedDaysOff,
            @NotNull @Size(max = 200) List<@Valid @NotNull IndisponibilidadeDto> unavailabilities) {

        /** O que um colega pode ver: nome, cargo, setor e posto. */
        FuncionarioDto paraColega() {
            return new FuncionarioDto(
                    id, name, role, sectorId, defaultPostId, BigDecimal.ZERO, List.of(), List.of(), List.of());
        }
    }

    @Schema(name = "CoverageNeed")
    public record NecessidadeDto(
            String id,
            @NotBlank String postId,
            @NotBlank String shiftId,
            @NotEmpty List<@NotNull @Min(0) @Max(6) Integer> weekdays,
            @NotNull @Min(1) @Max(1000) Integer quantity,
            @NotNull List<@NotBlank String> skillIds) {}

    @Schema(name = "RuleSetting")
    public record RegraDto(
            @NotNull
            @Schema(
                    type = "string",
                    allowableValues = {
                        "minRest",
                        "weeklyRest",
                        "maxWeeklyHours",
                        "maxConsecutiveDays",
                        "requiredSkill",
                        "unavailable"
                    })
            RegraId rule,

            String unitId,
            @NotNull Boolean enabled,
            @NotNull Gravidade severity,

            @Schema(description = "Horas ou dias; nulo nas regras sem parâmetro")
            Double value) {}

    @Schema(name = "Catalog")
    public record CatalogoDto(
            List<UnidadeDto> units,
            List<SetorDto> sectors,
            List<PostoDto> posts,
            List<HabilidadeDto> skills,
            List<FuncionarioDto> employees,
            List<ModeloTurnoDto> shifts,
            List<NecessidadeDto> needs,
            List<RegraDto> rules) {}

    /** Filtros das listas. Cada cadastro usa os que fazem sentido para ele. */
    public record Filtro(
            @Size(max = MAX_NOME) String q, String unitId, String sectorId, String postId, String shiftId) {}
}
