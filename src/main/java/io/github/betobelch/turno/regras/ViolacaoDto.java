package io.github.betobelch.turno.regras;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.github.betobelch.turno.regras.dominio.Gravidade;
import io.github.betobelch.turno.regras.dominio.RegraId;
import io.github.betobelch.turno.regras.dominio.Violacao;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

/** Uma violação como o front-end lê. Campos que não se aplicam à regra ficam de fora. */
@Schema(name = "Violation")
@JsonInclude(JsonInclude.Include.NON_NULL)
public record ViolacaoDto(
        String key,
        RegraId rule,
        Gravidade severity,
        String employeeId,
        LocalDate date,
        LocalDate otherDate,
        List<String> assignmentIds,
        long excess,
        @Schema(description = "Minutos ou dias medidos") Long actual,
        @Schema(description = "O limite, na mesma unidade") Long limit,
        List<String> missingSkillIds,
        @Schema(description = "Explicação em português") String message) {

    public static List<ViolacaoDto> de(Collection<Violacao> violacoes) {
        return violacoes.stream()
                .map(v -> new ViolacaoDto(
                        v.chave(),
                        v.regra(),
                        v.gravidade(),
                        v.funcionarioId(),
                        v.data(),
                        v.outraData(),
                        v.alocacoes(),
                        v.excesso(),
                        v.medido(),
                        v.limite(),
                        v.habilidadesFaltantes(),
                        v.mensagem()))
                .toList();
    }
}
