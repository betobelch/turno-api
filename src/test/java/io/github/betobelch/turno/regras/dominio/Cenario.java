package io.github.betobelch.turno.regras.dominio;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Os mesmos dados de apoio dos testes do motor em TypeScript (domain/testing/fixtures.ts). */
final class Cenario {

    static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");

    static final List<HorarioTurno> TURNOS = List.of(
            turno("M", "06:00", "14:00", 60),
            turno("T", "14:00", "22:00", 60),
            turno("N", "22:00", "06:00", 60),
            turno("P", "07:00", "19:00", 60));

    static final List<ConfiguracaoRegra> REGRAS = List.of(
            regra(RegraId.DESCANSO_MINIMO, Gravidade.BLOQUEIA, 11.0),
            regra(RegraId.FOLGA_SEMANAL, Gravidade.BLOQUEIA, 24.0),
            regra(RegraId.HORAS_POR_SEMANA, Gravidade.ALERTA, 44.0),
            regra(RegraId.DIAS_SEGUIDOS, Gravidade.BLOQUEIA, 6.0),
            regra(RegraId.HABILIDADE_OBRIGATORIA, Gravidade.BLOQUEIA, null),
            regra(RegraId.INDISPONIBILIDADE, Gravidade.BLOQUEIA, null));

    private Cenario() {}

    static HorarioTurno turno(String id, String inicio, String fim, int intervalo) {
        return new HorarioTurno(id, LocalTime.parse(inicio), LocalTime.parse(fim), intervalo);
    }

    static ConfiguracaoRegra regra(RegraId regra, Gravidade gravidade, Double valor) {
        return new ConfiguracaoRegra(regra, true, gravidade, valor);
    }

    static Pessoa pessoa(String id, String... habilidades) {
        return new Pessoa(id, "setor", Set.of(habilidades), Set.of(), List.of());
    }

    static MotorDeRegras motor() {
        return motor(SAO_PAULO, List.of(pessoa("ana"), pessoa("bia")), TURNOS, REGRAS);
    }

    /** Só com as regras citadas, para cada teste olhar uma coisa por vez. */
    static MotorDeRegras so(RegraId... regras) {
        return motor(SAO_PAULO, List.of(pessoa("ana"), pessoa("bia")), TURNOS, apenas(regras));
    }

    static List<ConfiguracaoRegra> apenas(RegraId... regras) {
        return REGRAS.stream()
                .filter(r -> Arrays.asList(regras).contains(r.regra()))
                .toList();
    }

    static MotorDeRegras motor(
            ZoneId fuso, Collection<Pessoa> pessoas, Collection<HorarioTurno> turnos, List<ConfiguracaoRegra> regras) {
        return new MotorDeRegras(new ContextoRegras(
                fuso,
                pessoas,
                turnos,
                Map.of("portaria", Set.of(), "patio", Set.of("cnh-d")),
                Map.of("cnh-d", "Habilitação D"),
                Map.of("setor", regras)));
    }

    static Alocacao trabalho(String pessoa, String data, String turno) {
        return trabalho(pessoa, data, turno, "portaria");
    }

    static Alocacao trabalho(String pessoa, String data, String turno, String posto) {
        return new Alocacao(pessoa + "-" + data + "-" + turno, pessoa, LocalDate.parse(data), turno, posto);
    }

    static List<Alocacao> dias(String pessoa, String de, String ate, String turno) {
        return LocalDate.parse(de)
                .datesUntil(LocalDate.parse(ate).plusDays(1))
                .map(d -> trabalho(pessoa, d.toString(), turno))
                .toList();
    }
}
