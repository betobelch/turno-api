package io.github.betobelch.turno.regras.dominio;

import com.fasterxml.jackson.annotation.JsonValue;

/** As regras do motor. {@link #SOBREPOSICAO} não é configurável: ninguém faz dois turnos ao mesmo tempo. */
public enum RegraId {
    DESCANSO_MINIMO("minRest", Unidade.HORAS),
    FOLGA_SEMANAL("weeklyRest", Unidade.HORAS),
    HORAS_POR_SEMANA("maxWeeklyHours", Unidade.HORAS),
    DIAS_SEGUIDOS("maxConsecutiveDays", Unidade.DIAS),
    HABILIDADE_OBRIGATORIA("requiredSkill", Unidade.NENHUMA),
    INDISPONIBILIDADE("unavailable", Unidade.NENHUMA),
    SOBREPOSICAO("overlap", Unidade.NENHUMA);

    /** Em que se mede o parâmetro da regra. */
    public enum Unidade {
        HORAS,
        DIAS,
        NENHUMA
    }

    private final String codigo;
    private final Unidade unidade;

    RegraId(String codigo, Unidade unidade) {
        this.codigo = codigo;
        this.unidade = unidade;
    }

    @JsonValue
    public String codigo() {
        return codigo;
    }

    public Unidade unidade() {
        return unidade;
    }

    public boolean configuravel() {
        return this != SOBREPOSICAO;
    }
}
