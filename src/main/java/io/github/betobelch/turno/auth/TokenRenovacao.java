package io.github.betobelch.turno.auth;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Token de renovação de uso único. Os que nascem de um mesmo login formam uma família. */
@Entity
class TokenRenovacao {

    @Id
    private UUID id;

    private String usuarioId;
    private UUID familia;

    @JdbcTypeCode(SqlTypes.CHAR)
    private String resumo;

    private Instant expiraEm;
    private Instant usadoEm;

    protected TokenRenovacao() {}

    TokenRenovacao(String usuarioId, UUID familia, String resumo, Instant expiraEm) {
        this.id = UUID.randomUUID();
        this.usuarioId = usuarioId;
        this.familia = familia;
        this.resumo = resumo;
        this.expiraEm = expiraEm;
    }

    String getUsuarioId() {
        return usuarioId;
    }

    UUID getFamilia() {
        return familia;
    }

    boolean foiUsado() {
        return usadoEm != null;
    }

    boolean expirou(Instant agora) {
        return !agora.isBefore(expiraEm);
    }

    void usar(Instant agora) {
        this.usadoEm = agora;
    }
}
