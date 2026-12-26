package io.github.betobelch.turno.cadastros;

import io.github.betobelch.turno.cadastros.CadastroDtos.FuncionarioDto;
import io.github.betobelch.turno.cadastros.CadastroDtos.HabilidadeDto;
import io.github.betobelch.turno.cadastros.CadastroDtos.IndisponibilidadeDto;
import io.github.betobelch.turno.cadastros.CadastroDtos.ModeloTurnoDto;
import io.github.betobelch.turno.cadastros.CadastroDtos.NecessidadeDto;
import io.github.betobelch.turno.cadastros.CadastroDtos.PostoDto;
import io.github.betobelch.turno.cadastros.CadastroDtos.RegraDto;
import io.github.betobelch.turno.cadastros.CadastroDtos.SetorDto;
import io.github.betobelch.turno.cadastros.CadastroDtos.UnidadeDto;
import io.github.betobelch.turno.regras.dominio.ConfiguracaoRegra;
import io.github.betobelch.turno.regras.dominio.HorarioTurno;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/** Entidade para DTO e de volta. */
public final class Mapeador {

    private Mapeador() {}

    public static UnidadeDto dto(Unidade u) {
        return new UnidadeDto(u.getId(), u.getNome(), u.getTipo(), u.getCidade(), u.getNoiteInicio(), u.getNoiteFim());
    }

    public static void copiar(UnidadeDto d, Unidade u) {
        u.preencher(d.name().strip(), d.kind(), d.city().strip(), d.nightStart(), d.nightEnd());
    }

    public static SetorDto dto(Setor s) {
        return new SetorDto(s.getId(), s.getNome(), s.getUnidadeId());
    }

    public static void copiar(SetorDto d, Setor s) {
        s.preencher(d.unitId(), d.name().strip());
    }

    public static HabilidadeDto dto(Habilidade h) {
        return new HabilidadeDto(h.getId(), h.getNome());
    }

    public static void copiar(HabilidadeDto d, Habilidade h) {
        h.preencher(d.name().strip());
    }

    public static PostoDto dto(Posto p) {
        return new PostoDto(p.getId(), p.getNome(), p.getSetorId(), ordenar(p.getHabilidades()));
    }

    public static void copiar(PostoDto d, Posto p) {
        p.preencher(d.sectorId(), d.name().strip(), d.requiredSkillIds());
    }

    public static ModeloTurnoDto dto(ModeloTurno m) {
        HorarioTurno h = m.horario();
        return new ModeloTurnoDto(
                m.getId(), m.getNome(), m.getCodigo(), h.inicio(), h.fim(), h.intervaloMinutos(), m.getCor());
    }

    public static void copiar(ModeloTurnoDto d, ModeloTurno m) {
        HorarioTurno horario = new HorarioTurno(m.getId(), d.start(), d.end(), d.breakMinutes());
        m.preencher(d.name().strip(), d.code().strip(), horario, d.color());
    }

    public static FuncionarioDto dto(Funcionario f) {
        return new FuncionarioDto(
                f.getId(),
                f.getNome(),
                f.getCargo(),
                f.getSetorId(),
                f.getPostoPadraoId(),
                f.getCargaSemanal(),
                ordenar(f.getHabilidades()),
                ordenar(f.getFolgasFixas()),
                f.getIndisponibilidades().stream()
                        .sorted(Comparator.comparing(Indisponibilidade::de).thenComparing(Indisponibilidade::id))
                        .map(i -> new IndisponibilidadeDto(i.id(), i.de(), i.ate()))
                        .toList());
    }

    public static void copiar(FuncionarioDto d, Funcionario f) {
        f.preencher(d.name().strip(), d.role().strip(), d.sectorId(), d.defaultPostId(), d.weeklyHours());
        List<Indisponibilidade> periodos = d.unavailabilities().stream()
                .map(i -> new Indisponibilidade(i.id(), i.from(), i.to()))
                .toList();
        f.preencherRestricoes(d.skillIds(), d.fixedDaysOff(), periodos);
    }

    public static NecessidadeDto dto(Necessidade n) {
        return new NecessidadeDto(
                n.getId(),
                n.getPostoId(),
                n.getModeloTurnoId(),
                ordenar(n.getDias()),
                n.getQuantidade(),
                ordenar(n.getHabilidades()));
    }

    public static void copiar(NecessidadeDto d, Necessidade n) {
        n.preencher(d.postId(), d.shiftId(), d.quantity(), d.weekdays(), d.skillIds());
    }

    public static RegraDto dto(RegraUnidade r) {
        ConfiguracaoRegra c = r.configuracao();
        return new RegraDto(c.regra(), r.getUnidadeId(), c.ativa(), c.gravidade(), c.valor());
    }

    private static <T extends Comparable<T>> List<T> ordenar(Collection<T> itens) {
        return itens.stream().sorted().toList();
    }
}
