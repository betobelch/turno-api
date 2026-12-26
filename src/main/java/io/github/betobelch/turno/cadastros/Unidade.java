package io.github.betobelch.turno.cadastros;

import io.github.betobelch.turno.comum.Entidade;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.LocalTime;

@Entity
public class Unidade extends Entidade {

    private String nome;

    @Enumerated(EnumType.STRING)
    private TipoUnidade tipo;

    private String cidade;
    /** Faixa contada como noturna nos relatórios desta unidade. */
    private LocalTime noiteInicio;

    private LocalTime noiteFim;

    protected Unidade() {}

    public Unidade(String id) {
        super(id);
    }

    void preencher(String novoNome, TipoUnidade novoTipo, String novaCidade, LocalTime inicio, LocalTime fim) {
        this.nome = novoNome;
        this.tipo = novoTipo;
        this.cidade = novaCidade;
        this.noiteInicio = inicio;
        this.noiteFim = fim;
    }

    public String getNome() {
        return nome;
    }

    public TipoUnidade getTipo() {
        return tipo;
    }

    public String getCidade() {
        return cidade;
    }

    public LocalTime getNoiteInicio() {
        return noiteInicio;
    }

    public LocalTime getNoiteFim() {
        return noiteFim;
    }
}
