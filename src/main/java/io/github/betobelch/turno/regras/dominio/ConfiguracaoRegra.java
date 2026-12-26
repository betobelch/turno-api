package io.github.betobelch.turno.regras.dominio;

/** @param valor horas ou dias, conforme a regra; nulo nas que não têm parâmetro */
public record ConfiguracaoRegra(RegraId regra, boolean ativa, Gravidade gravidade, Double valor) {

    long limiteEmMinutos() {
        return valor == null ? 0 : Math.round(valor * 60);
    }

    int limiteEmDias() {
        return valor == null ? 0 : valor.intValue();
    }
}
