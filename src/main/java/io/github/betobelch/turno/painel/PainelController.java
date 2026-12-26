package io.github.betobelch.turno.painel;

import io.github.betobelch.turno.painel.PainelDtos.HorasDto;
import io.github.betobelch.turno.painel.PainelDtos.PainelDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Painel e relatórios")
@RestController
@PreAuthorize("hasAnyRole('ADMIN', 'GESTOR')")
class PainelController {

    private static final MediaType CSV = MediaType.parseMediaType("text/csv;charset=UTF-8");

    private final PainelService servico;

    PainelController(PainelService servico) {
        this.servico = servico;
    }

    @Operation(summary = "Quem trabalha agora, quem entra em seguida e onde falta gente")
    @GetMapping("/today")
    PainelDto hoje(@RequestParam(required = false) String unitId) {
        return servico.hoje(unitId);
    }

    @Operation(summary = "Horas por funcionário no período: total e noturnas")
    @GetMapping("/reports/hours")
    List<HorasDto> horas(
            @RequestParam LocalDate from, @RequestParam LocalDate to, @RequestParam(required = false) String sectorId) {
        return servico.horas(from, to, sectorId);
    }

    @Operation(summary = "O mesmo relatório em CSV")
    @GetMapping(value = "/reports/hours.csv", produces = "text/csv")
    ResponseEntity<String> horasEmCsv(
            @RequestParam LocalDate from, @RequestParam LocalDate to, @RequestParam(required = false) String sectorId) {
        ContentDisposition anexo = ContentDisposition.attachment()
                .filename("horas-%s-a-%s.csv".formatted(from, to))
                .build();
        return ResponseEntity.ok()
                .contentType(CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION, anexo.toString())
                .body(servico.horasEmCsv(from, to, sectorId));
    }
}
