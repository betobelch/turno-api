package io.github.betobelch.turno.cadastros;

import io.github.betobelch.turno.comum.Entidade;
import jakarta.persistence.Entity;

@Entity
public class Habilidade extends Entidade {

    private String nome;

    protected Habilidade() {}

    public Habilidade(String id) {
        super(id);
    }

    void preencher(String novoNome) {
        this.nome = novoNome;
    }

    public String getNome() {
        return nome;
    }
}
