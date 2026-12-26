package io.github.betobelch.turno.auditoria;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Histórico")
@RestController
class AuditoriaController {

    private final AuditoriaService servico;

    AuditoriaController(AuditoriaService servico) {
        this.servico = servico;
    }

    @Operation(summary = "Alterações, da mais recente para a mais antiga")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTOR')")
    @GetMapping("/audit")
    AuditoriaService.PaginaDto listar(
            @RequestParam(defaultValue = "")
                    @Pattern(regexp = "(shift|week|swap|catalog|rules)?", message = "grupo desconhecido")
                    String group,
            @RequestParam(defaultValue = "0") @Min(0) @Max(100_000) int offset,
            @RequestParam(defaultValue = "50") @Min(1) @Max(200) int limit) {
        return servico.listar(group, offset, limit);
    }
}
