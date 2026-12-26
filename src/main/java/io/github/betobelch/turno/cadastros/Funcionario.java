package io.github.betobelch.turno.cadastros;

import io.github.betobelch.turno.comum.Calendario;
import io.github.betobelch.turno.comum.Entidade;
import io.github.betobelch.turno.regras.dominio.Pessoa;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.JoinColumn;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Entity
public class Funcionario extends Entidade {

    private String nome;
    private String cargo;
    private String setorId;
    /** Posto usado quando o turno é solto sem escolher outro. */
    private String postoPadraoId;

    private BigDecimal cargaSemanal;

    @ElementCollection
    @CollectionTable(name = "funcionario_habilidade", joinColumns = @JoinColumn(name = "funcionario_id"))
    @Column(name = "habilidade_id")
    private Set<String> habilidades = new HashSet<>();

    /** Dias da semana de folga fixa: 0 é domingo e 6 é sábado. */
    @ElementCollection
    @CollectionTable(name = "funcionario_folga", joinColumns = @JoinColumn(name = "funcionario_id"))
    @Column(name = "dia")
    private Set<Integer> folgasFixas = new HashSet<>();

    @ElementCollection
    @CollectionTable(name = "indisponibilidade", joinColumns = @JoinColumn(name = "funcionario_id"))
    private Set<Indisponibilidade> indisponibilidades = new HashSet<>();

    protected Funcionario() {}

    public Funcionario(String id) {
        super(id);
    }

    void preencher(String novoNome, String novoCargo, String novoSetorId, String novoPostoId, BigDecimal carga) {
        this.nome = novoNome;
        this.cargo = novoCargo;
        this.setorId = novoSetorId;
        this.postoPadraoId = novoPostoId;
        this.cargaSemanal = carga;
    }

    void preencherRestricoes(
            Collection<String> novasHabilidades,
            Collection<Integer> novasFolgas,
            Collection<Indisponibilidade> novosPeriodos) {
        Conjuntos.substituir(habilidades, novasHabilidades);
        Conjuntos.substituir(folgasFixas, novasFolgas);
        Conjuntos.substituir(indisponibilidades, novosPeriodos);
    }

    /** Só o que o motor de regras precisa saber. */
    public Pessoa paraRegras() {
        List<Pessoa.PeriodoBloqueado> periodos = indisponibilidades.stream()
                .sorted(Comparator.comparing(Indisponibilidade::de))
                .map(i -> new Pessoa.PeriodoBloqueado(i.de(), i.ate()))
                .toList();
        return new Pessoa(
                getId(),
                setorId,
                Set.copyOf(habilidades),
                folgasFixas.stream().map(Calendario::diaDoNumero).collect(Collectors.toUnmodifiableSet()),
                periodos);
    }

    public String getNome() {
        return nome;
    }

    public String getCargo() {
        return cargo;
    }

    public String getSetorId() {
        return setorId;
    }

    public String getPostoPadraoId() {
        return postoPadraoId;
    }

    public BigDecimal getCargaSemanal() {
        return cargaSemanal;
    }

    public Set<String> getHabilidades() {
        return habilidades;
    }

    public Set<Integer> getFolgasFixas() {
        return folgasFixas;
    }

    public Set<Indisponibilidade> getIndisponibilidades() {
        return indisponibilidades;
    }
}
