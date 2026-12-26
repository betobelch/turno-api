package io.github.betobelch.turno.cadastros;

import io.github.betobelch.turno.auth.Sessao;
import io.github.betobelch.turno.cadastros.CadastroDtos.CatalogoDto;
import io.github.betobelch.turno.cadastros.CadastroDtos.FuncionarioDto;
import io.github.betobelch.turno.cadastros.CadastroDtos.NecessidadeDto;
import io.github.betobelch.turno.cadastros.CadastroDtos.RegraDto;
import java.util.List;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Os cadastros que o front-end carrega ao entrar, já recortados pelo perfil. */
@Service
class CatalogoService {

    private static final Sort POR_ID = Sort.by("id");

    private final UnidadeRepository unidades;
    private final SetorRepository setores;
    private final PostoRepository postos;
    private final HabilidadeRepository habilidades;
    private final FuncionarioRepository funcionarios;
    private final ModeloTurnoRepository modelos;
    private final NecessidadeRepository necessidades;
    private final RegraUnidadeRepository regras;

    CatalogoService(
            UnidadeRepository unidades,
            SetorRepository setores,
            PostoRepository postos,
            HabilidadeRepository habilidades,
            FuncionarioRepository funcionarios,
            ModeloTurnoRepository modelos,
            NecessidadeRepository necessidades,
            RegraUnidadeRepository regras) {
        this.unidades = unidades;
        this.setores = setores;
        this.postos = postos;
        this.habilidades = habilidades;
        this.funcionarios = funcionarios;
        this.modelos = modelos;
        this.necessidades = necessidades;
        this.regras = regras;
    }

    @Transactional(readOnly = true)
    CatalogoDto tudo() {
        Sessao sessao = Sessao.atual();
        return new CatalogoDto(
                unidades.findAll(POR_ID).stream().map(Mapeador::dto).toList(),
                setores.findAll(POR_ID).stream().map(Mapeador::dto).toList(),
                postos.findAll(POR_ID).stream().map(Mapeador::dto).toList(),
                habilidades.findAll(POR_ID).stream().map(Mapeador::dto).toList(),
                pessoas(sessao),
                modelos.findAll(Sort.by("inicio", "id")).stream()
                        .map(Mapeador::dto)
                        .toList(),
                cobertura(sessao),
                regras(sessao));
    }

    /** Colegas veem só nome e cargo: bloqueios e folgas fixas são de cada um. */
    private List<FuncionarioDto> pessoas(Sessao sessao) {
        List<Funcionario> visiveis = sessao.ehAdmin()
                ? funcionarios.findAll(POR_ID)
                : funcionarios.findBySetorIdInOrderById(sessao.setores());
        return visiveis.stream()
                .map(Mapeador::dto)
                .map(f -> sessao.ehFuncionario() && !f.id().equals(sessao.funcionarioId()) ? f.paraColega() : f)
                .toList();
    }

    private List<NecessidadeDto> cobertura(Sessao sessao) {
        if (sessao.ehFuncionario()) {
            return List.of();
        }
        List<Necessidade> visiveis =
                sessao.ehAdmin() ? necessidades.findAll(POR_ID) : necessidades.dosSetores(sessao.setores());
        return visiveis.stream().map(Mapeador::dto).toList();
    }

    private List<RegraDto> regras(Sessao sessao) {
        return sessao.ehFuncionario()
                ? List.of()
                : regras.findAll().stream()
                        .map(Mapeador::dto)
                        .sorted((a, b) -> a.unitId().equals(b.unitId())
                                ? a.rule().compareTo(b.rule())
                                : a.unitId().compareTo(b.unitId()))
                        .toList();
    }
}
