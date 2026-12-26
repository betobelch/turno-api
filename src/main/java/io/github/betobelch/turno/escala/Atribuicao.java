package io.github.betobelch.turno.escala;

import io.github.betobelch.turno.comum.Entidade;
import io.github.betobelch.turno.regras.dominio.Alocacao;
import jakarta.persistence.Entity;
import java.time.LocalDate;
import java.util.UUID;

/** Um turno de um funcionário em um dia. */
@Entity
public class Atribuicao extends Entidade {

    private UUID escalaId;
    private String funcionarioId;
    private LocalDate data;
    private String modeloTurnoId;
    private String postoId;

    protected Atribuicao() {}

    public Atribuicao(UUID escalaId, Alocacao alocacao) {
        super(alocacao.id());
        preencher(escalaId, alocacao);
    }

    final void preencher(UUID novaEscalaId, Alocacao alocacao) {
        this.escalaId = novaEscalaId;
        this.funcionarioId = alocacao.funcionarioId();
        this.data = alocacao.data();
        this.modeloTurnoId = alocacao.turnoId();
        this.postoId = alocacao.postoId();
    }

    /** Só muda de dono. Quem chama confere as regras antes. */
    public void entregarA(String outroFuncionarioId) {
        this.funcionarioId = outroFuncionarioId;
    }

    public Alocacao alocacao() {
        return new Alocacao(getId(), funcionarioId, data, modeloTurnoId, postoId);
    }

    public UUID getEscalaId() {
        return escalaId;
    }
}
