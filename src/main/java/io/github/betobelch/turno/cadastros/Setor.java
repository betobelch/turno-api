package io.github.betobelch.turno.cadastros;

import io.github.betobelch.turno.comum.Entidade;
import jakarta.persistence.Entity;

@Entity
public class Setor extends Entidade {

    private String unidadeId;
    private String nome;

    protected Setor() {}

    public Setor(String id) {
        super(id);
    }

    void preencher(String novaUnidadeId, String novoNome) {
        this.unidadeId = novaUnidadeId;
        this.nome = novoNome;
    }

    public String getUnidadeId() {
        return unidadeId;
    }

    public String getNome() {
        return nome;
    }
}
