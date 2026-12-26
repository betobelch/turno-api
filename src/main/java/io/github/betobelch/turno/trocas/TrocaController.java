package io.github.betobelch.turno.trocas;

import io.github.betobelch.turno.comum.CodigoErro;
import io.github.betobelch.turno.comum.ErroApi;
import io.github.betobelch.turno.trocas.TrocaDtos.NovaTroca;
import io.github.betobelch.turno.trocas.TrocaDtos.TrocaDto;
import io.github.betobelch.turno.trocas.dominio.AcaoTroca;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Trocas")
@RestController
@RequestMapping("/swaps")
class TrocaController {

    private final TrocaService servico;

    TrocaController(TrocaService servico) {
        this.servico = servico;
    }

    @Operation(summary = "Pedidos que a pessoa pode ver")
    @GetMapping
    List<TrocaDto> listar() {
        return servico.listar();
    }

    @Operation(summary = "Pede troca ou oferece um turno próprio (funcionário)")
    @PreAuthorize("hasRole('FUNCIONARIO')")
    @PostMapping
    TrocaDto pedir(@Valid @RequestBody NovaTroca nova) {
        return servico.pedir(nova);
    }

    @Operation(summary = "Responde a um pedido: accept, decline, cancel, approve ou reject")
    @PostMapping("/{id}/{action}")
    TrocaDto agir(@PathVariable String id, @PathVariable String action) {
        AcaoTroca acao = AcaoTroca.de(action).orElseThrow(() -> new ErroApi(CodigoErro.NAO_ENCONTRADO));
        return servico.agir(id, acao);
    }
}
