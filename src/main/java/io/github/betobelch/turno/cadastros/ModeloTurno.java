package io.github.betobelch.turno.cadastros;

import io.github.betobelch.turno.comum.Entidade;
import io.github.betobelch.turno.regras.dominio.HorarioTurno;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.time.LocalTime;

@Entity
public class ModeloTurno extends Entidade {

    private String nome;
    private String codigo;
    private LocalTime inicio;
    private LocalTime fim;
    private int intervaloMinutos;

    @Enumerated(EnumType.STRING)
    private CorTurno cor;

    protected ModeloTurno() {}

    public ModeloTurno(String id) {
        super(id);
    }

    void preencher(String novoNome, String novoCodigo, HorarioTurno horario, CorTurno novaCor) {
        this.nome = novoNome;
        this.codigo = novoCodigo;
        this.inicio = horario.inicio();
        this.fim = horario.fim();
        this.intervaloMinutos = horario.intervaloMinutos();
        this.cor = novaCor;
    }

    public HorarioTurno horario() {
        return new HorarioTurno(getId(), inicio, fim, intervaloMinutos);
    }

    public String getNome() {
        return nome;
    }

    public String getCodigo() {
        return codigo;
    }

    public CorTurno getCor() {
        return cor;
    }
}
