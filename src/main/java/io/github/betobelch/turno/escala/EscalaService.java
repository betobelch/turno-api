package io.github.betobelch.turno.escala;

import io.github.betobelch.turno.auth.Sessao;
import io.github.betobelch.turno.cadastros.Funcionario;
import io.github.betobelch.turno.cadastros.FuncionarioRepository;
import io.github.betobelch.turno.cadastros.ModeloTurnoRepository;
import io.github.betobelch.turno.cadastros.Posto;
import io.github.betobelch.turno.cadastros.PostoRepository;
import io.github.betobelch.turno.cadastros.SetorRepository;
import io.github.betobelch.turno.comum.Calendario;
import io.github.betobelch.turno.comum.CodigoErro;
import io.github.betobelch.turno.comum.ErroApi;
import io.github.betobelch.turno.escala.EscalaDtos.AtribuicaoDto;
import io.github.betobelch.turno.escala.EscalaDtos.ConferenciaDto;
import io.github.betobelch.turno.escala.EscalaDtos.MudancaDto;
import io.github.betobelch.turno.escala.EscalaDtos.ResultadoDto;
import io.github.betobelch.turno.escala.EscalaDtos.SemanaDto;
import io.github.betobelch.turno.regras.MontadorDoMotor;
import io.github.betobelch.turno.regras.ViolacaoDto;
import io.github.betobelch.turno.regras.dominio.Alocacao;
import io.github.betobelch.turno.regras.dominio.MotorDeRegras;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Grava mudanças nos turnos. A ordem das conferências é: alcance, trava, estado, versão e regras. */
@Service
public class EscalaService {

    /** O que muda, com os turnos antigos e os setores envolvidos. */
    private record Plano(List<Alocacao> novos, Map<String, Atribuicao> anteriores, Map<String, String> setorPorPessoa) {

        List<Alocacao> tocados() {
            return Stream.concat(anteriores.values().stream().map(Atribuicao::alocacao), novos.stream())
                    .toList();
        }

        Set<String> pessoas() {
            return tocados().stream().map(Alocacao::funcionarioId).collect(Collectors.toSet());
        }
    }

    private final SemanasService semanas;
    private final LeituraEscalaService leitura;
    private final AtribuicaoRepository atribuicoes;
    private final FuncionarioRepository funcionarios;
    private final ModeloTurnoRepository modelos;
    private final PostoRepository postos;
    private final SetorRepository setores;
    private final MontadorDoMotor montador;
    private final HistoricoDaEscala historico;

    EscalaService(
            SemanasService semanas,
            LeituraEscalaService leitura,
            AtribuicaoRepository atribuicoes,
            FuncionarioRepository funcionarios,
            ModeloTurnoRepository modelos,
            PostoRepository postos,
            SetorRepository setores,
            MontadorDoMotor montador,
            HistoricoDaEscala historico) {
        this.semanas = semanas;
        this.leitura = leitura;
        this.atribuicoes = atribuicoes;
        this.funcionarios = funcionarios;
        this.modelos = modelos;
        this.postos = postos;
        this.setores = setores;
        this.montador = montador;
        this.historico = historico;
    }

    /**
     * Grava e remove turnos em uma operação só. No rascunho, um bloqueio é gravado e devolvido como pendência, para dar
     * para montar a semana aos poucos. Na escala publicada, ele impede a gravação.
     */
    @Transactional
    public ResultadoDto alterar(MudancaDto mudanca) {
        Set<String> ids = idsDe(mudanca.upserts(), mudanca.removals());
        travarSetores(mudanca.upserts(), ids);
        Plano plano = planejar(mudanca.upserts(), ids);
        Map<SemanasService.Chave, Escala> existentes = semanas.carregar(chavesDe(plano));

        boolean jaGravado = plano.novos().stream().allMatch(n -> {
                    Atribuicao anterior = plano.anteriores().get(n.id());
                    return anterior != null && anterior.alocacao().equals(n);
                })
                && plano.anteriores().size() == plano.novos().size();
        if (jaGravado) {
            // A resposta anterior se perdeu no caminho e a gravação foi repetida.
            return new ResultadoDto(emDtos(existentes.values()), List.of());
        }

        boolean publicada = false;
        for (SemanasService.Chave chave : chavesDe(plano)) {
            Escala escala = existentes.get(chave);
            if (escala != null && escala.getEstado() == EstadoEscala.FECHADA) {
                throw new ErroApi(CodigoErro.SEMANA_FECHADA);
            }
            semanas.conferirVersao(chave, escala, mudanca.weeks());
            publicada |= escala != null && escala.getEstado() == EstadoEscala.PUBLICADA;
        }
        MotorDeRegras.Resultado resultado = conferir(plano);
        if (publicada && !resultado.permitido()) {
            throw new ErroApi(CodigoErro.TEM_BLOQUEIOS, "A escala já está publicada e a mudança fere uma regra.")
                    .com("violations", ViolacaoDto.de(resultado.violacoes()));
        }

        Map<SemanasService.Chave, Escala> alteradas = semanas.registrarAlteracao(chavesDe(plano), existentes);
        gravar(plano, alteradas);
        return new ResultadoDto(emDtos(alteradas.values()), ViolacaoDto.de(resultado.violacoes()));
    }

    /** A mesma conferência de {@link #alterar}, sem gravar. É o que o quadro usa enquanto a peça está na mão. */
    @Transactional(readOnly = true)
    public ConferenciaDto validar(List<AtribuicaoDto> novos, List<String> removidos) {
        Set<String> ids = idsDe(novos, removidos);
        return ConferenciaDto.de(conferir(planejar(novos, ids)));
    }

    private static Set<String> idsDe(List<AtribuicaoDto> novos, List<String> removidos) {
        Set<String> ids = new HashSet<>(removidos);
        Set<String> vistos = new HashSet<>();
        for (AtribuicaoDto novo : novos) {
            if (!vistos.add(novo.id())) {
                throw ErroApi.campo("upserts", "o turno %s aparece mais de uma vez".formatted(novo.id()));
            }
        }
        ids.addAll(vistos);
        return ids;
    }

    private void travarSetores(List<AtribuicaoDto> novos, Set<String> ids) {
        Set<String> envolvidos = new TreeSet<>(atribuicoes.setoresDe(ids));
        envolvidos.addAll(setorPorPessoa(novos).values());
        if (!envolvidos.isEmpty()) {
            setores.travar(envolvidos);
        }
    }

    private Map<String, String> setorPorPessoa(List<AtribuicaoDto> novos) {
        Set<String> pessoas = novos.stream().map(AtribuicaoDto::employeeId).collect(Collectors.toSet());
        return funcionarios.findAllById(pessoas).stream()
                .collect(Collectors.toMap(Funcionario::getId, Funcionario::getSetorId));
    }

    private Plano planejar(List<AtribuicaoDto> novos, Set<String> ids) {
        Map<String, String> setorPorPessoa = setorPorPessoa(novos);
        conferirReferencias(novos, setorPorPessoa);
        Map<String, Atribuicao> anteriores =
                atribuicoes.findAllById(ids).stream().collect(Collectors.toMap(Atribuicao::getId, Function.identity()));
        Sessao sessao = Sessao.atual();
        atribuicoes.setoresDe(ids).forEach(sessao::exigirSetor);
        setorPorPessoa.values().forEach(sessao::exigirSetor);
        return new Plano(novos.stream().map(AtribuicaoDto::alocacao).toList(), anteriores, setorPorPessoa);
    }

    private void conferirReferencias(List<AtribuicaoDto> novos, Map<String, String> setorPorPessoa) {
        Map<String, String> setorPorPosto =
                postos.findAll().stream().collect(Collectors.toMap(Posto::getId, Posto::getSetorId));
        Set<String> turnos = modelos.findAll().stream().map(m -> m.getId()).collect(Collectors.toSet());
        for (int i = 0; i < novos.size(); i++) {
            AtribuicaoDto novo = novos.get(i);
            String campo = "upserts[" + i + "].";
            String setor = setorPorPessoa.get(novo.employeeId());
            if (setor == null) {
                throw ErroApi.campo(campo + "employeeId", "funcionário não encontrado");
            }
            if (!turnos.contains(novo.shiftId())) {
                throw ErroApi.campo(campo + "shiftId", "modelo de turno não encontrado");
            }
            if (!setor.equals(setorPorPosto.get(novo.postId()))) {
                throw ErroApi.campo(campo + "postId", "o posto não pertence ao setor do funcionário");
            }
        }
    }

    /** Semanas tocadas: a de cada turno antigo e a de cada turno novo. */
    private Set<SemanasService.Chave> chavesDe(Plano plano) {
        Set<SemanasService.Chave> chaves =
                new TreeSet<>(semanas.chavesDe(plano.anteriores().values()));
        plano.novos()
                .forEach(n -> chaves.add(new SemanasService.Chave(
                        plano.setorPorPessoa().get(n.funcionarioId()), Calendario.segundaDaSemana(n.data()))));
        return chaves;
    }

    private MotorDeRegras.Resultado conferir(Plano plano) {
        List<Alocacao> tocados = plano.tocados();
        if (tocados.isEmpty()) {
            return new MotorDeRegras.Resultado(List.of());
        }
        LocalDate de =
                tocados.stream().map(Alocacao::data).min(LocalDate::compareTo).orElseThrow();
        LocalDate ate =
                tocados.stream().map(Alocacao::data).max(LocalDate::compareTo).orElseThrow();
        List<Alocacao> antes = leitura.aoRedor(plano.pessoas(), de, ate);
        Set<String> trocados = new HashSet<>(plano.anteriores().keySet());
        List<Alocacao> depois = new ArrayList<>(
                antes.stream().filter(a -> !trocados.contains(a.id())).toList());
        depois.addAll(plano.novos());
        return montador.para(plano.pessoas()).conferirMudanca(antes, depois, plano.pessoas());
    }

    private void gravar(Plano plano, Map<SemanasService.Chave, Escala> escalas) {
        Map<String, Alocacao> antigas = new HashMap<>();
        plano.anteriores().forEach((id, a) -> antigas.put(id, a.alocacao()));
        Map<String, Atribuicao> sobrando = new LinkedHashMap<>(plano.anteriores());
        for (Alocacao novo : plano.novos()) {
            String setor = plano.setorPorPessoa().get(novo.funcionarioId());
            Escala escala = escalas.get(new SemanasService.Chave(setor, Calendario.segundaDaSemana(novo.data())));
            Atribuicao anterior = sobrando.remove(novo.id());
            if (anterior == null) {
                atribuicoes.save(new Atribuicao(escala.getId(), novo));
            } else {
                anterior.preencher(escala.getId(), novo);
            }
            historico.turnoGravado(setor, antigas.get(novo.id()), novo);
        }
        sobrando.values().forEach(removido -> {
            historico.turnoRemovido(semanas.setorDaEscala(removido.getEscalaId(), escalas), removido.alocacao());
            atribuicoes.delete(removido);
        });
    }

    private static List<SemanaDto> emDtos(Collection<Escala> escalas) {
        return escalas.stream().map(SemanaDto::de).toList();
    }
}
