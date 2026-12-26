package io.github.betobelch.turno.painel;

import io.github.betobelch.turno.auth.Sessao;
import io.github.betobelch.turno.cadastros.Funcionario;
import io.github.betobelch.turno.cadastros.FuncionarioRepository;
import io.github.betobelch.turno.cadastros.ModeloTurno;
import io.github.betobelch.turno.cadastros.ModeloTurnoRepository;
import io.github.betobelch.turno.cadastros.Posto;
import io.github.betobelch.turno.cadastros.PostoRepository;
import io.github.betobelch.turno.cadastros.Setor;
import io.github.betobelch.turno.cadastros.SetorRepository;
import io.github.betobelch.turno.cadastros.Unidade;
import io.github.betobelch.turno.cadastros.UnidadeRepository;
import io.github.betobelch.turno.comum.Calendario;
import io.github.betobelch.turno.escala.LeituraEscalaService;
import io.github.betobelch.turno.escala.dominio.Cobertura;
import io.github.betobelch.turno.painel.PainelDtos.FaltaDto;
import io.github.betobelch.turno.painel.PainelDtos.HorasDto;
import io.github.betobelch.turno.painel.PainelDtos.PainelDto;
import io.github.betobelch.turno.painel.PainelDtos.PresencaDto;
import io.github.betobelch.turno.painel.dominio.Csv;
import io.github.betobelch.turno.painel.dominio.HorasNoturnas;
import io.github.betobelch.turno.painel.dominio.Presenca;
import io.github.betobelch.turno.regras.dominio.Alocacao;
import io.github.betobelch.turno.regras.dominio.HorarioTurno;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.data.domain.Persistable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** O painel do dia e o relatório de horas. Só contam semanas publicadas ou fechadas. */
@Service
@Transactional(readOnly = true)
class PainelService {

    private static final double MINUTOS_POR_HORA = 60.0;

    private final LeituraEscalaService escala;
    private final FuncionarioRepository funcionarios;
    private final ModeloTurnoRepository modelos;
    private final PostoRepository postos;
    private final SetorRepository setores;
    private final UnidadeRepository unidades;
    private final Calendario calendario;

    PainelService(
            LeituraEscalaService escala,
            FuncionarioRepository funcionarios,
            ModeloTurnoRepository modelos,
            PostoRepository postos,
            SetorRepository setores,
            UnidadeRepository unidades,
            Calendario calendario) {
        this.escala = escala;
        this.funcionarios = funcionarios;
        this.modelos = modelos;
        this.postos = postos;
        this.setores = setores;
        this.unidades = unidades;
        this.calendario = calendario;
    }

    PainelDto hoje(String unidadeId) {
        List<String> alcance = escala.setoresNoAlcance(Sessao.atual(), unidadeId);
        Instant agora = calendario.agora();
        LocalDate hoje = calendario.hoje();
        // A véspera entra porque o turno da noite dela ainda pode estar em andamento.
        List<Alocacao> turnos = escala.valendo(alcance, hoje.minusDays(1), hoje.plusDays(1));
        Map<String, ModeloTurno> modelo = porId(modelos);
        Map<String, Posto> posto = porId(postos);
        Presenca presenca = Presenca.em(agora, turnos, horarios(modelo), calendario.fuso());
        Map<String, String> nomes = nomes(turnos);
        Function<Presenca.Item, PresencaDto> paraDto = i -> new PresencaDto(
                i.alocacao().id(),
                i.alocacao().funcionarioId(),
                nomes.get(i.alocacao().funcionarioId()),
                posto.get(i.alocacao().postoId()).getNome(),
                modelo.get(i.alocacao().turnoId()).getNome(),
                noFuso(i.intervalo().inicio()),
                noFuso(i.intervalo().fim()));
        return new PainelDto(
                agora.atZone(calendario.fuso()).toOffsetDateTime(),
                calendario.fuso().getId(),
                hoje,
                presenca.trabalhando().stream().map(paraDto).toList(),
                presenca.proximos().isEmpty()
                        ? null
                        : noFuso(presenca.proximos().getFirst().intervalo().inicio()),
                presenca.proximos().stream().map(paraDto).toList(),
                faltas(hoje, alcance, turnos, modelo, posto));
    }

    private List<FaltaDto> faltas(
            LocalDate hoje,
            List<String> alcance,
            List<Alocacao> turnos,
            Map<String, ModeloTurno> modelo,
            Map<String, Posto> posto) {
        return Cobertura.doDia(hoje, escala.necessidadesDe(alcance), turnos, escala.habilidadesPorPessoa(turnos))
                .stream()
                .flatMap(c -> c.itens().stream())
                .filter(i -> i.faltam() > 0)
                .map(i -> new FaltaDto(
                        i.necessidade().turnoId(),
                        modelo.get(i.necessidade().turnoId()).getNome(),
                        i.necessidade().postoId(),
                        posto.get(i.necessidade().postoId()).getNome(),
                        i.necessidade().quantidade(),
                        i.escalados()))
                .toList();
    }

    List<HorasDto> horas(LocalDate de, LocalDate ate, String setorId) {
        LeituraEscalaService.conferirPeriodo(de, ate);
        Sessao sessao = Sessao.atual();
        List<String> alcance;
        if (setorId == null || setorId.isBlank()) {
            alcance = escala.setoresNoAlcance(sessao, null);
        } else {
            sessao.exigirSetor(setorId);
            alcance = List.of(setorId);
        }
        Map<String, List<Alocacao>> porPessoa =
                escala.valendo(alcance, de, ate).stream().collect(Collectors.groupingBy(Alocacao::funcionarioId));
        Map<String, HorarioTurno> horario = horarios(porId(modelos));
        Map<String, Setor> setor = porId(setores);
        Map<String, Unidade> unidade = porId(unidades);
        return funcionarios.findBySetorIdInOrderById(alcance).stream()
                .map(f -> {
                    Setor doFuncionario = setor.get(f.getSetorId());
                    Unidade u = unidade.get(doFuncionario.getUnidadeId());
                    HorasNoturnas noite = new HorasNoturnas(u.getNoiteInicio(), u.getNoiteFim());
                    List<Alocacao> turnos = porPessoa.getOrDefault(f.getId(), List.of());
                    return new HorasDto(
                            f.getId(),
                            f.getNome(),
                            f.getCargo(),
                            f.getSetorId(),
                            doFuncionario.getNome(),
                            turnos.size(),
                            turnos.stream()
                                    .mapToLong(a ->
                                            horario.get(a.turnoId()).minutosTrabalhados(a.data(), calendario.fuso()))
                                    .sum(),
                            turnos.stream()
                                    .mapToLong(
                                            a -> noite.minutos(a.data(), horario.get(a.turnoId()), calendario.fuso()))
                                    .sum());
                })
                .toList();
    }

    String horasEmCsv(LocalDate de, LocalDate ate, String setorId) {
        List<List<Object>> linhas = new ArrayList<>();
        linhas.add(List.of("Funcionário", "Cargo", "Setor", "Turnos", "Horas", "Horas noturnas"));
        horas(de, ate, setorId)
                .forEach(h -> linhas.add(List.of(
                        h.employeeName(),
                        h.role(),
                        h.sectorName(),
                        h.shifts(),
                        emHoras(h.workedMinutes()),
                        emHoras(h.nightMinutes()))));
        return Csv.gerar(linhas);
    }

    private static double emHoras(long minutos) {
        return Math.round(minutos / MINUTOS_POR_HORA * 100) / 100.0;
    }

    private OffsetDateTime noFuso(long minuto) {
        return Instant.ofEpochSecond(minuto * 60).atZone(calendario.fuso()).toOffsetDateTime();
    }

    private Map<String, String> nomes(Collection<Alocacao> turnos) {
        List<String> ids =
                turnos.stream().map(Alocacao::funcionarioId).distinct().toList();
        return funcionarios.findAllById(ids).stream()
                .collect(Collectors.toMap(Funcionario::getId, Funcionario::getNome));
    }

    private static Map<String, HorarioTurno> horarios(Map<String, ModeloTurno> modelos) {
        return modelos.values().stream().collect(Collectors.toMap(ModeloTurno::getId, ModeloTurno::horario));
    }

    private static <T extends Persistable<String>> Map<String, T> porId(JpaRepository<T, String> repositorio) {
        return repositorio.findAll().stream().collect(Collectors.toMap(Persistable::getId, Function.identity()));
    }
}
