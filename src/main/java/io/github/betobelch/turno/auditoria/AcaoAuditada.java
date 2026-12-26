package io.github.betobelch.turno.auditoria;

import com.fasterxml.jackson.annotation.JsonValue;

public enum AcaoAuditada {
    TURNO_ATRIBUIDO("shift.assigned"),
    TURNO_REMOVIDO("shift.removed"),
    TURNO_ALTERADO("shift.changed"),
    SEMANA_PUBLICADA("week.published"),
    SEMANA_FECHADA("week.closed"),
    TROCA_PEDIDA("swap.requested"),
    TROCA_ACEITA("swap.accepted"),
    TROCA_DECLINADA("swap.declined"),
    TROCA_CANCELADA("swap.cancelled"),
    TROCA_APROVADA("swap.approved"),
    TROCA_RECUSADA("swap.rejected"),
    CADASTRO_CRIADO("catalog.created"),
    CADASTRO_ALTERADO("catalog.updated"),
    CADASTRO_EXCLUIDO("catalog.deleted"),
    REGRAS_ALTERADAS("rules.updated");

    private final String codigo;

    AcaoAuditada(String codigo) {
        this.codigo = codigo;
    }

    @JsonValue
    public String codigo() {
        return codigo;
    }

    /** A parte antes do ponto: shift, week, swap, catalog ou rules. */
    String grupo() {
        return codigo.substring(0, codigo.indexOf('.'));
    }
}
