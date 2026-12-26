package io.github.betobelch.turno.escala;

import io.github.betobelch.turno.auth.Sessao;
import io.github.betobelch.turno.cadastros.Funcionario;
import io.github.betobelch.turno.cadastros.FuncionarioRepository;
import io.github.betobelch.turno.cadastros.Necessidade;
import io.github.betobelch.turno.cadastros.NecessidadeRepository;
import io.github.betobelch.turno.cadastros.Setor;
import io.github.betobelch.turno.cadastros.SetorRepository;
import io.github.betobelch.turno.comum.Calendario;
import io.github.betobelch.turno.comum.CodigoErro;
import io.github.betobelch.turno.comum.ErroApi;
import io.github.betobelch.turno.escala.EscalaDtos.AtribuicaoDto;
import io.github.betobelch.turno.escala.EscalaDtos.CoberturaDiaDto;
import io.github.betobelch.turno.escala.EscalaDtos.CoberturaPostoDto;
import io.github.betobelch.turno.escala.EscalaDtos.CoberturaTurnoDto;
import io.github.betobelch.turno.escala.EscalaDtos.EscalaDto;
import io.github.betobelch.turno.escala.EscalaDtos.SemanaDto;
import io.github.betobelch.turno.escala.dominio.Cobertura;
import io.github.betobelch.turno.regras.MontadorDoMotor;
import io.github.betobelch.turno.regras.ViolacaoDto;
import io.github.betobelch.turno.regras.dominio.Alocacao;
import io.github.betobelch.turno.regras.dominio.Violacao;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Consultas da escala: o quadro, a cobertura e as pendências. */
@Service
@Transactional(readOnly = true)
public class LeituraEscalaService {

    /** Dias lidos além da mudança: as regras olham para antes e depois da semana. */
    static final int MARGEM = 35;

    private static final int MAX_DIAS = 400;
    private static final int DIAS_ATE_DOMINGO = 6;

    private final EscalaRepository escalas;
    private final AtribuicaoRepository atribuicoes;
    private final SetorRepository setores;
    private final FuncionarioRepository funcionarios;
    private final NecessidadeRepository necessidades;
    private final MontadorDoMotor montador;

    LeituraEscalaService(
            EscalaRepository escalas,
            AtribuicaoRepository atribuicoes,
            SetorRepository setores,
            FuncionarioRepository funcionarios,
            NecessidadeRepository necessidades,
            MontadorDoMotor montador) {
        this.escalas = escalas;
        this.atribuicoes = atribuicoes;
        this.setores = setores;
        this.funcionarios = funcionarios;
        this.necessidades = necessidades;
        this.montador = montador;
    }

    /** O funcionário não recebe rascunhos. */
    public EscalaDto quadro(LocalDate de, LocalDate ate, String unidadeId) {
        conferirPeriodo(de, ate);
        Sessao sessao = Sessao.atual();
        List<String> alcance = setoresNoAlcance(sessao, unidadeId);
        Set<EstadoEscala> estados = sessao.ehFuncionario()
                ? EnumSet.of(EstadoEscala.PUBLICADA, EstadoEscala.FECHADA)
                : EnumSet.allOf(EstadoEscala.class);
        return new EscalaDto(
                atribuicoes.dosSetores(alcance, estados, de, ate).stream()
                        .map(a -> AtribuicaoDto.de(a.alocacao()))
                        .toList(),
                escalas
                        .findBySetorIdInAndSemanaBetweenOrderBySemanaAscSetorIdAsc(
                                alcance, Calendario.segundaDaSemana(de), ate)
                        .stream()
                        .filter(e -> estados.contains(e.getEstado()))
                        .map(SemanaDto::de)
                        .toList());
    }

    /** Escalados contra necessários, por dia e turno, em uma semana. */
    public List<CoberturaDiaDto> cobertura(String setorId, LocalDate semana) {
        conferirSetorESemana(setorId, semana);
        List<Alocacao> turnos = doSetor(setorId, EnumSet.allOf(EstadoEscala.class), semana, domingo(semana));
        List<Cobertura.Necessidade> precisa = necessidadesDe(List.of(setorId));
        Map<String, Set<String>> habilidades = habilidadesPorPessoa(turnos);
        return semana.datesUntil(domingo(semana).plusDays(1))
                .map(dia -> new CoberturaDiaDto(
                        dia,
                        Cobertura.doDia(dia, precisa, turnos, habilidades).stream()
                                .map(LeituraEscalaService::paraDto)
                                .toList()))
                .toList();
    }

    /** Todas as violações da semana, inclusive as que já existiam. */
    public List<ViolacaoDto> pendencias(String setorId, LocalDate semana) {
        conferirSetorESemana(setorId, semana);
        return ViolacaoDto.de(violacoesDaSemana(setorId, semana));
    }

    List<Violacao> violacoesDaSemana(String setorId, LocalDate semana) {
        LocalDate domingo = domingo(semana);
        Set<String> pessoas = doSetor(setorId, EnumSet.allOf(EstadoEscala.class), semana, domingo).stream()
                .map(Alocacao::funcionarioId)
                .collect(Collectors.toSet());
        return montador.para(pessoas).avaliarEscala(aoRedor(pessoas, semana, domingo)).stream()
                .filter(v -> !v.data().isBefore(semana) && !v.data().isAfter(domingo))
                .toList();
    }

    /** Os turnos das pessoas, com a margem que as regras precisam. */
    public List<Alocacao> aoRedor(Collection<String> pessoas, LocalDate de, LocalDate ate) {
        return atribuicoes
                .findByFuncionarioIdInAndDataBetween(pessoas, de.minusDays(MARGEM), ate.plusDays(MARGEM))
                .stream()
                .map(Atribuicao::alocacao)
                .toList();
    }

    /** Turnos que valem de verdade: rascunho não conta como gente trabalhando. */
    public List<Alocacao> valendo(Collection<String> setorIds, LocalDate de, LocalDate ate) {
        return atribuicoes
                .dosSetores(setorIds, EnumSet.of(EstadoEscala.PUBLICADA, EstadoEscala.FECHADA), de, ate)
                .stream()
                .map(Atribuicao::alocacao)
                .toList();
    }

    public List<Cobertura.Necessidade> necessidadesDe(Collection<String> setorIds) {
        return necessidades.dosSetores(setorIds).stream()
                .map(Necessidade::paraCobertura)
                .toList();
    }

    public Map<String, Set<String>> habilidadesPorPessoa(Collection<Alocacao> turnos) {
        Set<String> pessoas = turnos.stream().map(Alocacao::funcionarioId).collect(Collectors.toSet());
        return funcionarios.findAllById(pessoas).stream()
                .collect(Collectors.toMap(Funcionario::getId, f -> Set.copyOf(f.getHabilidades())));
    }

    /** Setores da unidade que a pessoa pode ver; sem unidade, todos os que ela pode ver. */
    public List<String> setoresNoAlcance(Sessao sessao, String unidadeId) {
        return setores.findAll().stream()
                .filter(s -> unidadeId == null
                        || unidadeId.isBlank()
                        || s.getUnidadeId().equals(unidadeId))
                .map(Setor::getId)
                .filter(sessao::alcanca)
                .toList();
    }

    public static void conferirPeriodo(LocalDate de, LocalDate ate) {
        if (ate.isBefore(de)) {
            throw ErroApi.campo("to", "o fim não pode vir antes do início");
        }
        if (ChronoUnit.DAYS.between(de, ate) >= MAX_DIAS) {
            throw ErroApi.campo("to", "o período pode ter no máximo %d dias".formatted(MAX_DIAS));
        }
    }

    static void conferirSegunda(LocalDate semana) {
        if (!Calendario.segundaDaSemana(semana).equals(semana)) {
            throw ErroApi.campo("weekStart", "a semana começa na segunda-feira");
        }
    }

    static LocalDate domingo(LocalDate segunda) {
        return segunda.plusDays(DIAS_ATE_DOMINGO);
    }

    private void conferirSetorESemana(String setorId, LocalDate semana) {
        Sessao.atual().exigirSetor(setorId);
        if (!setores.existsById(setorId)) {
            throw new ErroApi(CodigoErro.NAO_ENCONTRADO);
        }
        conferirSegunda(semana);
    }

    private List<Alocacao> doSetor(String setorId, Set<EstadoEscala> estados, LocalDate de, LocalDate ate) {
        return atribuicoes.dosSetores(List.of(setorId), estados, de, ate).stream()
                .map(Atribuicao::alocacao)
                .toList();
    }

    private static CoberturaTurnoDto paraDto(Cobertura c) {
        return new CoberturaTurnoDto(
                c.turnoId(),
                c.necessarios(),
                c.preenchidos(),
                c.faltam(),
                c.sobram(),
                c.itens().stream()
                        .map(i -> new CoberturaPostoDto(
                                i.necessidade().id(),
                                i.necessidade().postoId(),
                                i.necessidade().quantidade(),
                                i.escalados()))
                        .toList());
    }
}
