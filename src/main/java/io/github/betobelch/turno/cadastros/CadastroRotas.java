package io.github.betobelch.turno.cadastros;

import io.github.betobelch.turno.cadastros.CadastroDtos.CatalogoDto;
import io.github.betobelch.turno.cadastros.CadastroDtos.FuncionarioDto;
import io.github.betobelch.turno.cadastros.CadastroDtos.HabilidadeDto;
import io.github.betobelch.turno.cadastros.CadastroDtos.ModeloTurnoDto;
import io.github.betobelch.turno.cadastros.CadastroDtos.NecessidadeDto;
import io.github.betobelch.turno.cadastros.CadastroDtos.PostoDto;
import io.github.betobelch.turno.cadastros.CadastroDtos.RegraDto;
import io.github.betobelch.turno.cadastros.CadastroDtos.SetorDto;
import io.github.betobelch.turno.cadastros.CadastroDtos.UnidadeDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Uma rota por cadastro, com as operações de {@link CadastroController}. */
final class CadastroRotas {

    private CadastroRotas() {}

    @RestController
    @RequestMapping("/units")
    static class UnidadesController extends CadastroController<UnidadeDto> {

        UnidadesController(Cadastros.Unidades servico) {
            super(servico);
        }
    }

    @RestController
    @RequestMapping("/sectors")
    static class SetoresController extends CadastroController<SetorDto> {

        SetoresController(Cadastros.Setores servico) {
            super(servico);
        }
    }

    @RestController
    @RequestMapping("/posts")
    static class PostosController extends CadastroController<PostoDto> {

        PostosController(Cadastros.Postos servico) {
            super(servico);
        }
    }

    @RestController
    @RequestMapping("/skills")
    static class HabilidadesController extends CadastroController<HabilidadeDto> {

        HabilidadesController(Cadastros.Habilidades servico) {
            super(servico);
        }
    }

    @RestController
    @RequestMapping("/employees")
    static class FuncionariosController extends CadastroController<FuncionarioDto> {

        FuncionariosController(Cadastros.Funcionarios servico) {
            super(servico);
        }
    }

    @RestController
    @RequestMapping("/shifts")
    static class ModelosTurnoController extends CadastroController<ModeloTurnoDto> {

        ModelosTurnoController(Cadastros.ModelosTurno servico) {
            super(servico);
        }
    }

    @RestController
    @RequestMapping("/needs")
    static class NecessidadesController extends CadastroController<NecessidadeDto> {

        NecessidadesController(Cadastros.Necessidades servico) {
            super(servico);
        }
    }

    @Tag(name = "Cadastros")
    @RestController
    static class CatalogoController {

        private final CatalogoService catalogo;
        private final RegrasService regras;

        CatalogoController(CatalogoService catalogo, RegrasService regras) {
            this.catalogo = catalogo;
            this.regras = regras;
        }

        @Operation(summary = "Todos os cadastros de uma vez, no alcance do perfil")
        @GetMapping("/catalog")
        CatalogoDto tudo() {
            return catalogo.tudo();
        }

        @Operation(summary = "Substitui as regras da unidade (administrador)")
        @PreAuthorize("hasRole('ADMIN')")
        @PutMapping("/units/{id}/rules")
        List<RegraDto> regras(@PathVariable String id, @RequestBody List<@Valid @NotNull RegraDto> novas) {
            return regras.substituir(id, novas);
        }
    }
}
