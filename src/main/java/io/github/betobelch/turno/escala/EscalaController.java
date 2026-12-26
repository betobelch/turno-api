package io.github.betobelch.turno.escala;

import io.github.betobelch.turno.escala.EscalaDtos.CoberturaDiaDto;
import io.github.betobelch.turno.escala.EscalaDtos.ConferenciaDto;
import io.github.betobelch.turno.escala.EscalaDtos.EscalaDto;
import io.github.betobelch.turno.escala.EscalaDtos.MudancaDto;
import io.github.betobelch.turno.escala.EscalaDtos.PreviaDto;
import io.github.betobelch.turno.escala.EscalaDtos.ResultadoDto;
import io.github.betobelch.turno.escala.EscalaDtos.SemanasDto;
import io.github.betobelch.turno.escala.EscalaDtos.TransicaoDto;
import io.github.betobelch.turno.regras.ViolacaoDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Escala")
@RestController
@RequestMapping("/schedule")
class EscalaController {

    private static final String ESCALA = "hasAnyRole('ADMIN', 'GESTOR')";

    private final EscalaService escala;
    private final SemanasService semanas;
    private final LeituraEscalaService leitura;

    EscalaController(EscalaService escala, SemanasService semanas, LeituraEscalaService leitura) {
        this.escala = escala;
        this.semanas = semanas;
        this.leitura = leitura;
    }

    @Operation(summary = "Turnos e situação das semanas em um período")
    @GetMapping
    EscalaDto quadro(
            @RequestParam LocalDate from, @RequestParam LocalDate to, @RequestParam(required = false) String unitId) {
        return leitura.quadro(from, to, unitId);
    }

    @Operation(summary = "Grava e remove turnos em uma operação só")
    @PreAuthorize(ESCALA)
    @PostMapping("/changes")
    ResultadoDto alterar(@Valid @RequestBody MudancaDto mudanca) {
        return escala.alterar(mudanca);
    }

    @Operation(summary = "Confere uma mudança com as regras, sem gravar")
    @PreAuthorize(ESCALA)
    @PostMapping("/validate")
    ConferenciaDto validar(@Valid @RequestBody PreviaDto previa) {
        return escala.validar(previa.upserts(), previa.removals());
    }

    @Operation(summary = "Pendências da semana de um setor")
    @PreAuthorize(ESCALA)
    @GetMapping("/issues")
    List<ViolacaoDto> pendencias(@RequestParam String sectorId, @RequestParam LocalDate weekStart) {
        return leitura.pendencias(sectorId, weekStart);
    }

    @Operation(summary = "Escalados contra necessários, por dia e turno")
    @PreAuthorize(ESCALA)
    @GetMapping("/coverage")
    List<CoberturaDiaDto> cobertura(@RequestParam String sectorId, @RequestParam LocalDate weekStart) {
        return leitura.cobertura(sectorId, weekStart);
    }

    @Operation(summary = "Publica rascunhos sem bloqueios")
    @PreAuthorize(ESCALA)
    @PostMapping("/publish")
    SemanasDto publicar(@Valid @RequestBody TransicaoDto pedido) {
        return semanas.publicar(pedido.weeks());
    }

    @Operation(summary = "Fecha semanas publicadas, sem volta")
    @PreAuthorize(ESCALA)
    @PostMapping("/close")
    SemanasDto fechar(@Valid @RequestBody TransicaoDto pedido) {
        return semanas.fechar(pedido.weeks());
    }
}
