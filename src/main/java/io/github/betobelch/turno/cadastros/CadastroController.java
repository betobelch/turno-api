package io.github.betobelch.turno.cadastros;

import io.github.betobelch.turno.cadastros.CadastroDtos.Filtro;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;

/** As cinco operações dos cadastros. O corpo da lista é um array; o total vai em X-Total-Count. */
@Tag(name = "Cadastros")
abstract class CadastroController<D> {

    private final CadastroService<?, D> servico;

    CadastroController(CadastroService<?, D> servico) {
        this.servico = servico;
    }

    @Operation(summary = "Lista com filtros, ordenação e paginação")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTOR')")
    @GetMapping
    ResponseEntity<List<D>> listar(
            @Valid @ParameterObject Filtro filtro, @ParameterObject @PageableDefault(size = 100) Pageable pagina) {
        Page<D> resultado = servico.listar(filtro, pagina);
        return ResponseEntity.ok()
                .header("X-Total-Count", String.valueOf(resultado.getTotalElements()))
                .body(resultado.getContent());
    }

    @Operation(summary = "Um cadastro")
    @PreAuthorize("hasAnyRole('ADMIN', 'GESTOR')")
    @GetMapping("/{id}")
    D obter(@PathVariable String id) {
        return servico.obter(id);
    }

    @Operation(summary = "Cria um cadastro (administrador)")
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping
    D criar(@Valid @RequestBody D dto) {
        return servico.criar(dto);
    }

    @Operation(summary = "Substitui um cadastro (administrador)")
    @PreAuthorize("hasRole('ADMIN')")
    @PutMapping("/{id}")
    D alterar(@PathVariable String id, @Valid @RequestBody D dto) {
        return servico.alterar(id, dto);
    }

    @Operation(summary = "Exclui um cadastro que não esteja em uso (administrador)")
    @PreAuthorize("hasRole('ADMIN')")
    @DeleteMapping("/{id}")
    void excluir(@PathVariable String id) {
        servico.excluir(id);
    }
}
