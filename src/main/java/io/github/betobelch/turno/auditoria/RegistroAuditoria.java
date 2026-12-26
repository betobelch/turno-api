package io.github.betobelch.turno.auditoria;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "auditoria")
class RegistroAuditoria {

    @Id
    private UUID id;

    /** Gerada pelo banco: desempata registros do mesmo instante. */
    @Column(insertable = false, updatable = false)
    private Long ordem;

    private Instant instante;
    private String atorId;
    private String atorNome;

    @Enumerated(EnumType.STRING)
    private AcaoAuditada acao;

    private String setorId;
    private String assunto;
    private String detalhe;
    private LocalDate data;

    @JdbcTypeCode(SqlTypes.JSON)
    private String antes;

    @JdbcTypeCode(SqlTypes.JSON)
    private String depois;

    protected RegistroAuditoria() {}

    RegistroAuditoria(Instant instante, String atorId, String atorNome, Evento evento, String antes, String depois) {
        this.id = UUID.randomUUID();
        this.instante = instante;
        this.atorId = atorId;
        this.atorNome = atorNome;
        this.acao = evento.acao();
        this.setorId = evento.setorId();
        this.assunto = evento.assunto();
        this.detalhe = evento.detalhe();
        this.data = evento.data();
        this.antes = antes;
        this.depois = depois;
    }

    UUID getId() {
        return id;
    }

    Instant getInstante() {
        return instante;
    }

    String getAtorNome() {
        return atorNome;
    }

    AcaoAuditada getAcao() {
        return acao;
    }

    String getSetorId() {
        return setorId;
    }

    String getAssunto() {
        return assunto;
    }

    String getDetalhe() {
        return detalhe;
    }

    LocalDate getData() {
        return data;
    }

    String getAntes() {
        return antes;
    }

    String getDepois() {
        return depois;
    }
}
