package io.github.betobelch.turno.cadastros;

import io.github.betobelch.turno.comum.Calendario;
import io.github.betobelch.turno.comum.Entidade;
import io.github.betobelch.turno.escala.dominio.Cobertura;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;
import java.util.stream.Collectors;

/** Quantas pessoas um posto precisa em um turno, em certos dias da semana. */
@Entity
public class Necessidade extends Entidade {

    private String postoId;
    private String modeloTurnoId;
    private int quantidade;

    @ElementCollection
    @CollectionTable(name = "necessidade_dia", joinColumns = @JoinColumn(name = "necessidade_id"))
    @Column(name = "dia")
    private Set<Integer> dias = new HashSet<>();

    @ElementCollection
    @CollectionTable(name = "necessidade_habilidade", joinColumns = @JoinColumn(name = "necessidade_id"))
    @Column(name = "habilidade_id")
    private Set<String> habilidades = new HashSet<>();

    protected Necessidade() {}

    public Necessidade(String id) {
        super(id);
    }

    void preencher(
            String novoPostoId,
            String novoModeloId,
            int novaQuantidade,
            Collection<Integer> novosDias,
            Collection<String> novasHabilidades) {
        this.postoId = novoPostoId;
        this.modeloTurnoId = novoModeloId;
        this.quantidade = novaQuantidade;
        Conjuntos.substituir(dias, novosDias);
        Conjuntos.substituir(habilidades, novasHabilidades);
    }

    public Cobertura.Necessidade paraCobertura() {
        return new Cobertura.Necessidade(
                getId(),
                postoId,
                modeloTurnoId,
                dias.stream().map(Calendario::diaDoNumero).collect(Collectors.toUnmodifiableSet()),
                quantidade,
                Set.copyOf(habilidades));
    }

    public String getPostoId() {
        return postoId;
    }

    public String getModeloTurnoId() {
        return modeloTurnoId;
    }

    public int getQuantidade() {
        return quantidade;
    }

    public Set<Integer> getDias() {
        return dias;
    }

    public Set<String> getHabilidades() {
        return habilidades;
    }
}
