package io.github.betobelch.turno.cadastros;

import jakarta.persistence.Embeddable;
import java.time.LocalDate;

/** Período bloqueado. De propósito, não existe campo para o motivo. */
@Embeddable
public record Indisponibilidade(String id, LocalDate de, LocalDate ate) {}
