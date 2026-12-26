package io.github.betobelch.turno.cadastros;

import io.github.betobelch.turno.auditoria.AuditoriaService;
import io.github.betobelch.turno.auth.Sessao;
import io.github.betobelch.turno.cadastros.CadastroDtos.Filtro;
import io.github.betobelch.turno.cadastros.CadastroDtos.FuncionarioDto;
import io.github.betobelch.turno.cadastros.CadastroDtos.HabilidadeDto;
import io.github.betobelch.turno.cadastros.CadastroDtos.ModeloTurnoDto;
import io.github.betobelch.turno.cadastros.CadastroDtos.NecessidadeDto;
import io.github.betobelch.turno.cadastros.CadastroDtos.PostoDto;
import io.github.betobelch.turno.cadastros.CadastroDtos.SetorDto;
import io.github.betobelch.turno.cadastros.CadastroDtos.UnidadeDto;
import io.github.betobelch.turno.comum.Calendario;
import io.github.betobelch.turno.comum.CodigoErro;
import io.github.betobelch.turno.comum.ErroApi;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import java.util.Map;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

/** O que cada cadastro tem de próprio. */
final class Cadastros {

    private static final String NOME = "nome";
    private static final String SETOR = "setorId";

    private Cadastros() {}

    @Service
    static class Unidades extends CadastroService<Unidade, UnidadeDto> {

        private final RegrasService regras;

        Unidades(UnidadeRepository repositorio, AuditoriaService auditoria, RegrasService regras) {
            super(repositorio, auditoria, Map.of("name", NOME, "city", "cidade"));
            this.regras = regras;
        }

        @Override
        protected Unidade nova(String id) {
            return new Unidade(id);
        }

        @Override
        protected UnidadeDto paraDto(Unidade u) {
            return Mapeador.dto(u);
        }

        @Override
        protected void copiar(UnidadeDto d, Unidade u) {
            Mapeador.copiar(d, u);
        }

        @Override
        protected String rotulo(UnidadeDto d) {
            return d.name();
        }

        @Override
        protected Specification<Unidade> filtrar(Filtro f, Sessao s) {
            return contem(f.q(), NOME, "cidade");
        }

        @Override
        protected void depoisDeCriar(Unidade u) {
            regras.criarPadrao(u.getId());
        }
    }

    @Service
    static class Setores extends CadastroService<Setor, SetorDto> {

        Setores(SetorRepository repositorio, AuditoriaService auditoria) {
            super(repositorio, auditoria, Map.of("name", NOME, "unitId", "unidadeId"));
        }

        @Override
        protected Setor nova(String id) {
            return new Setor(id);
        }

        @Override
        protected SetorDto paraDto(Setor s) {
            return Mapeador.dto(s);
        }

        @Override
        protected void copiar(SetorDto d, Setor s) {
            Mapeador.copiar(d, s);
        }

        @Override
        protected String rotulo(SetorDto d) {
            return d.name();
        }

        @Override
        protected Specification<Setor> filtrar(Filtro f, Sessao s) {
            return Specification.allOf(contem(f.q(), NOME), igual("unidadeId", f.unitId()));
        }
    }

    @Service
    static class Habilidades extends CadastroService<Habilidade, HabilidadeDto> {

        Habilidades(HabilidadeRepository repositorio, AuditoriaService auditoria) {
            super(repositorio, auditoria, Map.of("name", NOME));
        }

        @Override
        protected Habilidade nova(String id) {
            return new Habilidade(id);
        }

        @Override
        protected HabilidadeDto paraDto(Habilidade h) {
            return Mapeador.dto(h);
        }

        @Override
        protected void copiar(HabilidadeDto d, Habilidade h) {
            Mapeador.copiar(d, h);
        }

        @Override
        protected String rotulo(HabilidadeDto d) {
            return d.name();
        }

        @Override
        protected Specification<Habilidade> filtrar(Filtro f, Sessao s) {
            return contem(f.q(), NOME);
        }
    }

    @Service
    static class Postos extends CadastroService<Posto, PostoDto> {

        private final PostoRepository postos;

        Postos(PostoRepository postos, AuditoriaService auditoria) {
            super(postos, auditoria, Map.of("name", NOME, "sectorId", SETOR));
            this.postos = postos;
        }

        @Override
        protected Posto nova(String id) {
            return new Posto(id);
        }

        @Override
        protected PostoDto paraDto(Posto p) {
            return Mapeador.dto(p);
        }

        @Override
        protected void copiar(PostoDto d, Posto p) {
            Mapeador.copiar(d, p);
        }

        @Override
        protected String rotulo(PostoDto d) {
            return d.name();
        }

        @Override
        protected String setorDe(PostoDto d) {
            return d.sectorId();
        }

        @Override
        protected Specification<Posto> filtrar(Filtro f, Sessao s) {
            return Specification.allOf(contem(f.q(), NOME), igual(SETOR, f.sectorId()), naUnidade(f.unitId()));
        }

        @Override
        protected void validar(PostoDto novo, Posto atual) {
            if (atual != null && !atual.getSetorId().equals(novo.sectorId()) && postos.emUso(atual.getId())) {
                throw new ErroApi(CodigoErro.EM_USO, "O posto tem funcionários ou turnos e não pode mudar de setor.");
            }
        }
    }

    @Service
    static class ModelosTurno extends CadastroService<ModeloTurno, ModeloTurnoDto> {

        ModelosTurno(ModeloTurnoRepository repositorio, AuditoriaService auditoria) {
            super(repositorio, auditoria, Map.of("name", NOME, "code", "codigo", "start", "inicio"));
        }

        @Override
        protected ModeloTurno nova(String id) {
            return new ModeloTurno(id);
        }

        @Override
        protected ModeloTurnoDto paraDto(ModeloTurno m) {
            return Mapeador.dto(m);
        }

        @Override
        protected void copiar(ModeloTurnoDto d, ModeloTurno m) {
            Mapeador.copiar(d, m);
        }

        @Override
        protected String rotulo(ModeloTurnoDto d) {
            return d.name();
        }

        @Override
        protected Specification<ModeloTurno> filtrar(Filtro f, Sessao s) {
            return contem(f.q(), NOME, "codigo");
        }
    }

    @Service
    static class Funcionarios extends CadastroService<Funcionario, FuncionarioDto> {

        private final FuncionarioRepository funcionarios;
        private final PostoRepository postos;
        private final Calendario calendario;

        Funcionarios(
                FuncionarioRepository funcionarios,
                PostoRepository postos,
                AuditoriaService auditoria,
                Calendario calendario) {
            super(
                    funcionarios,
                    auditoria,
                    Map.of("name", NOME, "role", "cargo", "sectorId", SETOR, "weeklyHours", "cargaSemanal"));
            this.funcionarios = funcionarios;
            this.postos = postos;
            this.calendario = calendario;
        }

        @Override
        protected Funcionario nova(String id) {
            return new Funcionario(id);
        }

        @Override
        protected FuncionarioDto paraDto(Funcionario f) {
            return Mapeador.dto(f);
        }

        @Override
        protected void copiar(FuncionarioDto d, Funcionario f) {
            Mapeador.copiar(d, f);
        }

        @Override
        protected String rotulo(FuncionarioDto d) {
            return d.name();
        }

        @Override
        protected String setorDe(FuncionarioDto d) {
            return d.sectorId();
        }

        @Override
        protected Specification<Funcionario> filtrar(Filtro f, Sessao s) {
            Specification<Funcionario> alcance = s.ehAdmin()
                    ? Specification.unrestricted()
                    : (r, q, cb) -> r.get(SETOR).in(s.setores());
            return Specification.allOf(
                    alcance, contem(f.q(), NOME, "cargo"), igual(SETOR, f.sectorId()), naUnidade(f.unitId()));
        }

        @Override
        protected void validar(FuncionarioDto novo, Funcionario atual) {
            boolean postoDoSetor = postos.findById(novo.defaultPostId())
                    .filter(p -> p.getSetorId().equals(novo.sectorId()))
                    .isPresent();
            if (!postoDoSetor) {
                throw ErroApi.campo("defaultPostId", "o posto não pertence ao setor do funcionário");
            }
            boolean mudaDeSetor = atual != null && !atual.getSetorId().equals(novo.sectorId());
            if (mudaDeSetor && funcionarios.temTurnoDesde(atual.getId(), calendario.hoje())) {
                throw new ErroApi(
                        CodigoErro.EM_USO, "Remova os turnos de hoje em diante antes de mudar o funcionário de setor.");
            }
        }
    }

    @Service
    static class Necessidades extends CadastroService<Necessidade, NecessidadeDto> {

        private final PostoRepository postos;
        private final ModeloTurnoRepository modelos;

        Necessidades(
                NecessidadeRepository repositorio,
                AuditoriaService auditoria,
                PostoRepository postos,
                ModeloTurnoRepository modelos) {
            super(
                    repositorio,
                    auditoria,
                    Map.of("postId", "postoId", "shiftId", "modeloTurnoId", "quantity", "quantidade"));
            this.postos = postos;
            this.modelos = modelos;
        }

        @Override
        protected Necessidade nova(String id) {
            return new Necessidade(id);
        }

        @Override
        protected NecessidadeDto paraDto(Necessidade n) {
            return Mapeador.dto(n);
        }

        @Override
        protected void copiar(NecessidadeDto d, Necessidade n) {
            Mapeador.copiar(d, n);
        }

        /** Necessidade não tem nome próprio. */
        @Override
        protected String rotulo(NecessidadeDto d) {
            String posto = postos.findById(d.postId()).map(Posto::getNome).orElse("?");
            return posto + " · "
                    + modelos.findById(d.shiftId()).map(ModeloTurno::getNome).orElse("?");
        }

        @Override
        protected String setorDe(NecessidadeDto d) {
            return postos.findById(d.postId()).map(Posto::getSetorId).orElse(null);
        }

        @Override
        protected Specification<Necessidade> filtrar(Filtro f, Sessao s) {
            Specification<Necessidade> doSetor = (r, q, cb) -> {
                if (s.ehAdmin() && f.sectorId() == null) {
                    return null;
                }
                Subquery<String> doPosto = q.subquery(String.class);
                Root<Posto> posto = doPosto.from(Posto.class);
                var alcance = s.ehAdmin() ? cb.conjunction() : posto.get(SETOR).in(s.setores());
                var escolhido = f.sectorId() == null ? cb.conjunction() : cb.equal(posto.get(SETOR), f.sectorId());
                return r.get("postoId").in(doPosto.select(posto.get("id")).where(alcance, escolhido));
            };
            return Specification.allOf(doSetor, igual("postoId", f.postId()), igual("modeloTurnoId", f.shiftId()));
        }
    }

    /** Para cadastros ligados a um setor: só os da unidade. */
    private static <T> Specification<T> naUnidade(String unidadeId) {
        if (unidadeId == null || unidadeId.isBlank()) {
            return Specification.unrestricted();
        }
        return (r, q, cb) -> {
            Subquery<String> setores = q.subquery(String.class);
            Root<Setor> setor = setores.from(Setor.class);
            return r.get(SETOR).in(setores.select(setor.get("id")).where(cb.equal(setor.get("unidadeId"), unidadeId)));
        };
    }
}
