package io.github.betobelch.turno.trocas;

import io.github.betobelch.turno.comum.CodigoErro;
import io.github.betobelch.turno.comum.Entidade;
import io.github.betobelch.turno.comum.ErroApi;
import io.github.betobelch.turno.regras.dominio.Troca;
import io.github.betobelch.turno.trocas.dominio.AcaoTroca;
import io.github.betobelch.turno.trocas.dominio.EstadoTroca;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

@Entity
@Table(name = "troca")
public class PedidoTroca extends Entidade {

    @Enumerated(EnumType.STRING)
    private TipoTroca tipo;

    @Enumerated(EnumType.STRING)
    private EstadoTroca estado;

    private String solicitanteId;
    /** Em ofertas, fica nulo até alguém aceitar. */
    private String colegaId;

    @Embedded
    @AttributeOverride(name = "id", column = @Column(name = "turno_id"))
    @AttributeOverride(name = "funcionarioId", column = @Column(name = "turno_funcionario_id"))
    @AttributeOverride(name = "data", column = @Column(name = "turno_data"))
    @AttributeOverride(name = "modeloId", column = @Column(name = "turno_modelo_id"))
    @AttributeOverride(name = "postoId", column = @Column(name = "turno_posto_id"))
    private TurnoGuardado turno;

    @Embedded
    @AttributeOverride(name = "id", column = @Column(name = "turno_colega_id"))
    @AttributeOverride(name = "funcionarioId", column = @Column(name = "turno_colega_funcionario_id"))
    @AttributeOverride(name = "data", column = @Column(name = "turno_colega_data"))
    @AttributeOverride(name = "modeloId", column = @Column(name = "turno_colega_modelo_id"))
    @AttributeOverride(name = "postoId", column = @Column(name = "turno_colega_posto_id"))
    private TurnoGuardado turnoDoColega;

    private Instant criadaEm;

    @Version
    private Long versao;

    protected PedidoTroca() {}

    private PedidoTroca(TipoTroca tipo, TurnoGuardado turno, TurnoGuardado turnoDoColega, Instant agora) {
        super(UUID.randomUUID().toString());
        this.tipo = tipo;
        this.estado = EstadoTroca.PEDIDA;
        this.solicitanteId = turno.funcionarioId();
        this.colegaId = turnoDoColega == null ? null : turnoDoColega.funcionarioId();
        this.turno = turno;
        this.turnoDoColega = turnoDoColega;
        this.criadaEm = agora;
    }

    public static PedidoTroca oferta(TurnoGuardado turno, Instant agora) {
        return new PedidoTroca(TipoTroca.OFERTA, turno, null, agora);
    }

    public static PedidoTroca troca(TurnoGuardado turno, TurnoGuardado turnoDoColega, Instant agora) {
        return new PedidoTroca(TipoTroca.TROCA, turno, turnoDoColega, agora);
    }

    /** Recusa com 409 a ação que não cabe no estado atual. */
    public void aplicar(AcaoTroca acao) {
        this.estado = estado.depoisDe(acao)
                .orElseThrow(() -> new ErroApi(CodigoErro.TROCA_EM_OUTRO_ESTADO)
                        .com("status", estado.codigo())
                        .com("action", acao.codigo()));
    }

    public void assumidaPor(String funcionarioId) {
        this.colegaId = funcionarioId;
    }

    List<TurnoGuardado> turnos() {
        return Stream.of(turno, turnoDoColega).filter(t -> t != null).toList();
    }

    Troca paraRegras() {
        return new Troca(solicitanteId, turno.id(), colegaId, turnoDoColega == null ? null : turnoDoColega.id());
    }

    TipoTroca getTipo() {
        return tipo;
    }

    EstadoTroca getEstado() {
        return estado;
    }

    String getSolicitanteId() {
        return solicitanteId;
    }

    String getColegaId() {
        return colegaId;
    }

    TurnoGuardado getTurno() {
        return turno;
    }

    TurnoGuardado getTurnoDoColega() {
        return turnoDoColega;
    }

    Instant getCriadaEm() {
        return criadaEm;
    }
}
