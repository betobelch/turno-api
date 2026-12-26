package io.github.betobelch.turno.escala;

import io.github.betobelch.turno.regras.ViolacaoDto;
import io.github.betobelch.turno.regras.dominio.Alocacao;
import io.github.betobelch.turno.regras.dominio.MotorDeRegras;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;

public final class EscalaDtos {

    private static final int MAX_LOTE = 2000;

    private EscalaDtos() {}

    @Schema(name = "Assignment")
    public record AtribuicaoDto(
            @NotBlank @Size(max = 64) String id,
            @NotBlank String employeeId,
            @NotNull LocalDate date,
            @NotBlank String shiftId,
            @NotBlank String postId) {

        public static AtribuicaoDto de(Alocacao a) {
            return new AtribuicaoDto(a.id(), a.funcionarioId(), a.data(), a.turnoId(), a.postoId());
        }

        Alocacao alocacao() {
            return new Alocacao(id, employeeId, date, shiftId, postId);
        }
    }

    @Schema(name = "WeekSchedule")
    public record SemanaDto(String sectorId, LocalDate weekStart, EstadoEscala status, long version) {

        static SemanaDto de(Escala e) {
            return new SemanaDto(e.getSetorId(), e.getSemana(), e.getEstado(), e.getVersao());
        }
    }

    /** @param version a versão que a pessoa está vendo; nula se a semana ainda não tem registro */
    @Schema(name = "WeekRef")
    public record SemanaRef(
            @NotBlank String sectorId,
            @NotNull LocalDate weekStart,

            @Schema(description = "Versão lida; nula quando a semana ainda não tem registro")
            Long version) {}

    @Schema(name = "ScheduleResponse")
    public record EscalaDto(List<AtribuicaoDto> assignments, List<SemanaDto> weeks) {}

    @Schema(name = "ChangeSet")
    public record MudancaDto(
            @NotNull @Size(max = MAX_LOTE) List<@Valid @NotNull AtribuicaoDto> upserts,
            @NotNull @Size(max = MAX_LOTE) List<@NotBlank String> removals,
            @NotNull @Size(max = MAX_LOTE) List<@Valid @NotNull SemanaRef> weeks) {}

    @Schema(name = "ChangeResult")
    public record ResultadoDto(List<SemanaDto> weeks, List<ViolacaoDto> violations) {}

    @Schema(name = "ChangePreview")
    public record PreviaDto(
            @NotNull @Size(max = MAX_LOTE) List<@Valid @NotNull AtribuicaoDto> upserts,
            @NotNull @Size(max = MAX_LOTE) List<@NotBlank String> removals) {}

    @Schema(name = "ChangeCheck")
    public record ConferenciaDto(boolean allowed, List<ViolacaoDto> violations) {

        static ConferenciaDto de(MotorDeRegras.Resultado resultado) {
            return new ConferenciaDto(resultado.permitido(), ViolacaoDto.de(resultado.violacoes()));
        }
    }

    @Schema(name = "WeekTransition")
    public record TransicaoDto(@NotEmpty @Size(max = 200) List<@Valid @NotNull SemanaRef> weeks) {}

    @Schema(name = "WeeksResult")
    public record SemanasDto(List<SemanaDto> weeks) {}

    @Schema(name = "DayCoverage")
    public record CoberturaDiaDto(LocalDate date, List<CoberturaTurnoDto> shifts) {}

    /** @param filled vagas preenchidas: a sobra de um posto não esconde a falta de outro */
    @Schema(name = "ShiftCoverage")
    public record CoberturaTurnoDto(
            String shiftId, int needed, int filled, int missing, int extra, List<CoberturaPostoDto> needs) {}

    @Schema(name = "NeedCoverage")
    public record CoberturaPostoDto(String needId, String postId, int quantity, int scheduled) {}
}
