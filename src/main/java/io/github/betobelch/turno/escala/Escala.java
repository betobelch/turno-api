package io.github.betobelch.turno.escala;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * A escala de um setor em uma semana, que começa na segunda-feira. É dela a versão: mexer em qualquer turno da semana
 * conta como mexer na escala.
 */
@Entity
public class Escala {

    @Id
    private UUID id;

    private String setorId;
    private LocalDate semana;

    @Enumerated(EnumType.STRING)
    private EstadoEscala estado;

    private String alteradaPor;
    private Instant alteradaEm;

    @Version
    private Long versao;

    protected Escala() {}

    public Escala(String setorId, LocalDate semana, EstadoEscala estado, String autor, Instant agora) {
        this.id = UUID.randomUUID();
        this.setorId = setorId;
        this.semana = semana;
        this.estado = estado;
        registrarAlteracao(autor, agora);
    }

    public final void registrarAlteracao(String autor, Instant agora) {
        this.alteradaPor = autor;
        this.alteradaEm = agora;
    }

    void mudarPara(EstadoEscala novo) {
        this.estado = novo;
    }

    public UUID getId() {
        return id;
    }

    public String getSetorId() {
        return setorId;
    }

    public LocalDate getSemana() {
        return semana;
    }

    public EstadoEscala getEstado() {
        return estado;
    }

    public String getAlteradaPor() {
        return alteradaPor;
    }

    public Instant getAlteradaEm() {
        return alteradaEm;
    }

    public Long getVersao() {
        return versao;
    }
}
