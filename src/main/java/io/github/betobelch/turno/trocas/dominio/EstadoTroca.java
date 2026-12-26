package io.github.betobelch.turno.trocas.dominio;

import com.fasterxml.jackson.annotation.JsonValue;
import java.util.Map;
import java.util.Optional;

/** Situação de um pedido e para onde cada ação leva. O que não está no mapa não é permitido. */
public enum EstadoTroca {
    PEDIDA("pending"),
    ACEITA("accepted"),
    APROVADA("approved"),
    RECUSADA("rejected"),
    RECUSADA_PELO_COLEGA("declined"),
    CANCELADA("cancelled");

    private static final Map<EstadoTroca, Map<AcaoTroca, EstadoTroca>> TRANSICOES = Map.of(
            PEDIDA,
                    Map.of(
                            AcaoTroca.ACEITAR, ACEITA,
                            AcaoTroca.DECLINAR, RECUSADA_PELO_COLEGA,
                            AcaoTroca.CANCELAR, CANCELADA),
            ACEITA,
                    Map.of(
                            AcaoTroca.APROVAR, APROVADA,
                            AcaoTroca.RECUSAR, RECUSADA,
                            AcaoTroca.CANCELAR, CANCELADA));

    private final String codigo;

    EstadoTroca(String codigo) {
        this.codigo = codigo;
    }

    @JsonValue
    public String codigo() {
        return codigo;
    }

    /** Vazio quando a ação não cabe neste estado. */
    public Optional<EstadoTroca> depoisDe(AcaoTroca acao) {
        return Optional.ofNullable(TRANSICOES.getOrDefault(this, Map.of()).get(acao));
    }

    public boolean aberta() {
        return TRANSICOES.containsKey(this);
    }
}
