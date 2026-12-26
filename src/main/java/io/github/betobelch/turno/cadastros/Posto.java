package io.github.betobelch.turno.cadastros;

import io.github.betobelch.turno.comum.Entidade;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

@Entity
public class Posto extends Entidade {

    private String setorId;
    private String nome;

    @ElementCollection
    @CollectionTable(name = "posto_habilidade", joinColumns = @JoinColumn(name = "posto_id"))
    @Column(name = "habilidade_id")
    private Set<String> habilidades = new HashSet<>();

    protected Posto() {}

    public Posto(String id) {
        super(id);
    }

    void preencher(String novoSetorId, String novoNome, Collection<String> exigidas) {
        this.setorId = novoSetorId;
        this.nome = novoNome;
        Conjuntos.substituir(habilidades, exigidas);
    }

    public String getSetorId() {
        return setorId;
    }

    public String getNome() {
        return nome;
    }

    public Set<String> getHabilidades() {
        return habilidades;
    }
}
