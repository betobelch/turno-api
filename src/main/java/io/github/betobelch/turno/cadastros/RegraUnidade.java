package io.github.betobelch.turno.cadastros;

import io.github.betobelch.turno.regras.dominio.ConfiguracaoRegra;
import io.github.betobelch.turno.regras.dominio.Gravidade;
import io.github.betobelch.turno.regras.dominio.RegraId;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.io.Serializable;
import java.math.BigDecimal;

/** Regra do motor configurada para uma unidade. */
@Entity
public class RegraUnidade {

    @Embeddable
    public record Chave(
            String unidadeId, @Enumerated(EnumType.STRING) RegraId regra) implements Serializable {}

    @EmbeddedId
    private Chave chave;

    private boolean ativa;

    @Enumerated(EnumType.STRING)
    private Gravidade gravidade;

    private BigDecimal valor;

    protected RegraUnidade() {}

    public RegraUnidade(String unidadeId, ConfiguracaoRegra configuracao) {
        this.chave = new Chave(unidadeId, configuracao.regra());
        this.ativa = configuracao.ativa();
        this.gravidade = configuracao.gravidade();
        this.valor = configuracao.valor() == null ? null : BigDecimal.valueOf(configuracao.valor());
    }

    public String getUnidadeId() {
        return chave.unidadeId();
    }

    public ConfiguracaoRegra configuracao() {
        return new ConfiguracaoRegra(chave.regra(), ativa, gravidade, valor == null ? null : valor.doubleValue());
    }
}
