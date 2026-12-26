package io.github.betobelch.turno.trocas;

import io.github.betobelch.turno.auditoria.AcaoAuditada;
import io.github.betobelch.turno.auditoria.AuditoriaService;
import io.github.betobelch.turno.auditoria.Evento;
import io.github.betobelch.turno.auth.Sessao;
import io.github.betobelch.turno.cadastros.FuncionarioRepository;
import io.github.betobelch.turno.cadastros.SetorRepository;
import io.github.betobelch.turno.comum.Calendario;
import io.github.betobelch.turno.comum.CodigoErro;
import io.github.betobelch.turno.comum.ErroApi;
import io.github.betobelch.turno.escala.EscalaDeTrocas;
import io.github.betobelch.turno.escala.EstadoEscala;
import io.github.betobelch.turno.escala.HistoricoDaEscala;
import io.github.betobelch.turno.regras.MontadorDoMotor;
import io.github.betobelch.turno.regras.ViolacaoDto;
import io.github.betobelch.turno.regras.dominio.Alocacao;
import io.github.betobelch.turno.regras.dominio.MotorDeRegras;
import io.github.betobelch.turno.trocas.TrocaDtos.NovaTroca;
import io.github.betobelch.turno.trocas.TrocaDtos.TrocaDto;
import io.github.betobelch.turno.trocas.dominio.AcaoTroca;
import io.github.betobelch.turno.trocas.dominio.EstadoTroca;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Pedidos de troca, do funcionário que pede ao gestor que aprova. */
@Service
class TrocaService {

    private static final List<EstadoTroca> ABERTOS =
            Stream.of(EstadoTroca.values()).filter(EstadoTroca::aberta).toList();

    private static final Map<EstadoTroca, AcaoAuditada> NO_HISTORICO = Map.of(
            EstadoTroca.PEDIDA, AcaoAuditada.TROCA_PEDIDA,
            EstadoTroca.ACEITA, AcaoAuditada.TROCA_ACEITA,
            EstadoTroca.RECUSADA_PELO_COLEGA, AcaoAuditada.TROCA_DECLINADA,
            EstadoTroca.CANCELADA, AcaoAuditada.TROCA_CANCELADA,
            EstadoTroca.APROVADA, AcaoAuditada.TROCA_APROVADA,
            EstadoTroca.RECUSADA, AcaoAuditada.TROCA_RECUSADA);

    private final PedidoTrocaRepository pedidos;
    private final EscalaDeTrocas escala;
    private final FuncionarioRepository funcionarios;
    private final SetorRepository setores;
    private final MontadorDoMotor montador;
    private final AuditoriaService auditoria;
    private final HistoricoDaEscala historico;
    private final Calendario calendario;

    TrocaService(
            PedidoTrocaRepository pedidos,
            EscalaDeTrocas escala,
            FuncionarioRepository funcionarios,
            SetorRepository setores,
            MontadorDoMotor montador,
            AuditoriaService auditoria,
            HistoricoDaEscala historico,
            Calendario calendario) {
        this.pedidos = pedidos;
        this.escala = escala;
        this.funcionarios = funcionarios;
        this.setores = setores;
        this.montador = montador;
        this.auditoria = auditoria;
        this.historico = historico;
        this.calendario = calendario;
    }

    /** O funcionário vê os pedidos em que está e as ofertas abertas do setor. */
    @Transactional(readOnly = true)
    public List<TrocaDto> listar() {
        Sessao sessao = Sessao.atual();
        List<PedidoTroca> visiveis = sessao.ehAdmin() ? pedidos.findAll() : pedidos.dosSetores(sessao.setores());
        return visiveis.stream()
                .filter(p -> !sessao.ehFuncionario()
                        || participa(p, sessao)
                        || p.getTipo() == TipoTroca.OFERTA && p.getEstado() == EstadoTroca.PEDIDA)
                .map(TrocaDto::de)
                .toList();
    }

    @Transactional
    public TrocaDto pedir(NovaTroca nova) {
        Sessao sessao = Sessao.atual();
        setores.travar(sessao.setores());
        Alocacao meu = escala.turno(nova.assignmentId())
                .filter(a -> a.funcionarioId().equals(sessao.funcionarioId()))
                .orElseThrow(() -> ErroApi.campo("assignmentId", "escolha um turno seu"));
        PedidoTroca pedido;
        if (nova.type() == TipoTroca.TROCA) {
            Alocacao outro = turnoDeColega(nova.colleagueAssignmentId(), sessao);
            conferirDisponivel(meu, sessao);
            conferirDisponivel(outro, sessao);
            pedido = PedidoTroca.troca(TurnoGuardado.de(meu), TurnoGuardado.de(outro), calendario.agora());
        } else {
            conferirDisponivel(meu, sessao);
            pedido = PedidoTroca.oferta(TurnoGuardado.de(meu), calendario.agora());
        }
        pedidos.saveAndFlush(pedido);
        registrar(pedido, null);
        return TrocaDto.de(pedido);
    }

    /**
     * Aceitar, declinar, cancelar, aprovar ou recusar. Na aprovação, as regras são conferidas de novo e os turnos mudam
     * de dono na mesma transação.
     */
    @Transactional
    public TrocaDto agir(String id, AcaoTroca acao) {
        Sessao sessao = Sessao.atual();
        String setorId = pedidos.findById(id)
                .map(p -> setorDe(p.getSolicitanteId()))
                .orElseThrow(() -> new ErroApi(CodigoErro.NAO_ENCONTRADO));
        sessao.exigirSetor(setorId);
        // Depois da trava, ninguém mais muda este pedido nem a escala do setor.
        setores.travar(List.of(setorId));
        PedidoTroca pedido = escala.recarregar(pedidos.findById(id).orElseThrow());
        conferirQuem(pedido, sessao, acao);
        TrocaDto antes = TrocaDto.de(pedido);
        pedido.aplicar(acao);
        if (acao == AcaoTroca.ACEITAR || acao == AcaoTroca.APROVAR) {
            conferirAtualizado(pedido, setorId);
        }
        if (acao == AcaoTroca.ACEITAR && pedido.getTipo() == TipoTroca.OFERTA) {
            pedido.assumidaPor(sessao.funcionarioId());
        }
        if (acao == AcaoTroca.APROVAR) {
            trocarTurnos(pedido);
        }
        pedidos.flush();
        registrar(pedido, antes);
        return TrocaDto.de(pedido);
    }

    private Alocacao turnoDeColega(String id, Sessao sessao) {
        String campo = "colleagueAssignmentId";
        if (id == null) {
            throw ErroApi.campo(campo, "escolha o turno do colega");
        }
        return escala.turno(id)
                .filter(a -> !a.funcionarioId().equals(sessao.funcionarioId()))
                .orElseThrow(() -> ErroApi.campo(campo, "escolha o turno de um colega"));
    }

    private void conferirDisponivel(Alocacao turno, Sessao sessao) {
        sessao.exigirSetor(setorDe(turno.funcionarioId()));
        if (escala.estadoDoTurno(turno.id()) != EstadoEscala.PUBLICADA) {
            throw new ErroApi(CodigoErro.SEMANA_NAO_PUBLICADA);
        }
        conferirFuturo(turno);
        if (pedidos.existeComTurno(turno.id(), ABERTOS)) {
            throw new ErroApi(CodigoErro.TROCA_JA_ABERTA);
        }
    }

    private void conferirFuturo(Alocacao turno) {
        if (!turno.data().isAfter(calendario.hoje())) {
            throw new ErroApi(CodigoErro.TROCA_NO_PASSADO);
        }
    }

    private static boolean participa(PedidoTroca pedido, Sessao sessao) {
        String eu = sessao.funcionarioId();
        return pedido.getSolicitanteId().equals(eu) || eu.equals(pedido.getColegaId());
    }

    /** Quem pode fazer o quê, sem olhar o estado: o estado errado é 409, a pessoa errada é 403. */
    private static void conferirQuem(PedidoTroca pedido, Sessao sessao, AcaoTroca acao) {
        boolean souQuemPediu = pedido.getSolicitanteId().equals(sessao.funcionarioId());
        boolean souOColega = sessao.ehFuncionario() && sessao.funcionarioId().equals(pedido.getColegaId());
        boolean oferta = pedido.getTipo() == TipoTroca.OFERTA;
        boolean pode = switch (acao) {
            case CANCELAR -> souQuemPediu;
            case ACEITAR -> sessao.ehFuncionario() && !souQuemPediu && (oferta || souOColega);
            case DECLINAR -> souOColega && !oferta;
            case APROVAR, RECUSAR -> !sessao.ehFuncionario();
        };
        if (!pode) {
            throw new ErroApi(CodigoErro.PROIBIDO, "Esta ação cabe a outra pessoa.");
        }
    }

    /** O gestor pode ter mudado um dos turnos, ou o dia pode ter passado, depois do pedido. */
    private void conferirAtualizado(PedidoTroca pedido, String setorId) {
        for (TurnoGuardado guardado : pedido.turnos()) {
            Alocacao atual = escala.turno(guardado.id()).orElse(null);
            if (!guardado.alocacao().equals(atual) || !setorId.equals(setorDe(guardado.funcionarioId()))) {
                throw new ErroApi(CodigoErro.TROCA_DESATUALIZADA);
            }
            conferirFuturo(atual);
            if (escala.estadoDoTurno(guardado.id()) == EstadoEscala.FECHADA) {
                throw new ErroApi(CodigoErro.SEMANA_FECHADA);
            }
        }
        if (pedido.getColegaId() != null && !setorId.equals(setorDe(pedido.getColegaId()))) {
            throw new ErroApi(CodigoErro.TROCA_DESATUALIZADA);
        }
    }

    private void trocarTurnos(PedidoTroca pedido) {
        List<String> pessoas = List.of(pedido.getSolicitanteId(), pedido.getColegaId());
        List<Alocacao> turnos =
                pedido.turnos().stream().map(TurnoGuardado::alocacao).toList();
        MotorDeRegras.Resultado resultado =
                montador.para(pessoas).conferirTroca(escala.aoRedor(pessoas, turnos), pedido.paraRegras());
        if (!resultado.permitido()) {
            throw new ErroApi(CodigoErro.TEM_BLOQUEIOS, "A troca fere uma regra de quem vai assumir o turno.")
                    .com("violations", ViolacaoDto.de(resultado.violacoes()));
        }
        escala.aplicar(pedido.paraRegras(), turnos);
    }

    private String setorDe(String funcionarioId) {
        return funcionarios
                .findById(funcionarioId)
                .orElseThrow(() -> new ErroApi(CodigoErro.TROCA_DESATUALIZADA))
                .getSetorId();
    }

    private void registrar(PedidoTroca pedido, TrocaDto antes) {
        String nomes = Stream.of(pedido.getSolicitanteId(), pedido.getColegaId())
                .filter(id -> id != null)
                .map(historico::nomeDe)
                .collect(Collectors.joining(" ↔ "));
        auditoria.registrar(new Evento(
                NO_HISTORICO.get(pedido.getEstado()),
                setorDe(pedido.getSolicitanteId()),
                nomes,
                historico.descrever(pedido.getTurno().alocacao()),
                pedido.getTurno().data(),
                antes,
                TrocaDto.de(pedido)));
    }
}
