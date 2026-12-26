package io.github.betobelch.turno.regras.dominio;

import static io.github.betobelch.turno.regras.dominio.Cenario.SAO_PAULO;
import static io.github.betobelch.turno.regras.dominio.Cenario.TURNOS;
import static io.github.betobelch.turno.regras.dominio.Cenario.apenas;
import static io.github.betobelch.turno.regras.dominio.Cenario.dias;
import static io.github.betobelch.turno.regras.dominio.Cenario.motor;
import static io.github.betobelch.turno.regras.dominio.Cenario.pessoa;
import static io.github.betobelch.turno.regras.dominio.Cenario.trabalho;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * O Brasil não tem horário de verão desde 2019, mas pode voltar a ter. Nova York serve de fuso hipotético: em
 * 01/11/2026 o relógio volta uma hora, e em 14/03/2027 adianta uma.
 */
class HorarioDeVeraoTest {

    private static final ZoneId COM_HORARIO_DE_VERAO = ZoneId.of("America/New_York");
    private static final HorarioTurno NOITE = TURNOS.get(2);

    private static MotorDeRegras descansoEm(ZoneId fuso) {
        return motor(fuso, List.of(pessoa("ana")), TURNOS, apenas(RegraId.DESCANSO_MINIMO));
    }

    @Test
    @DisplayName("a noite em que o relógio volta tem nove horas, e a que adianta tem sete")
    void duracaoReal() {
        assertThat(NOITE.em(LocalDate.parse("2026-10-31"), COM_HORARIO_DE_VERAO).duracao())
                .isEqualTo(9 * 60);
        assertThat(NOITE.em(LocalDate.parse("2027-03-13"), COM_HORARIO_DE_VERAO).duracao())
                .isEqualTo(7 * 60);
        assertThat(NOITE.em(LocalDate.parse("2026-10-31"), SAO_PAULO).duracao()).isEqualTo(8 * 60);
        assertThat(NOITE.minutosTrabalhados(LocalDate.parse("2026-10-31"), COM_HORARIO_DE_VERAO))
                .isEqualTo(8 * 60);
    }

    @Test
    @DisplayName("o descanso encolhe quando o relógio adianta entre dois turnos")
    void descansoEncolhe() {
        // Plantão até 19h de sábado e manhã às 6h de domingo: 11 horas no relógio.
        List<Alocacao> turnos = List.of(trabalho("ana", "2027-03-13", "P"), trabalho("ana", "2027-03-14", "M"));

        assertThat(descansoEm(SAO_PAULO).avaliarEscala(turnos)).isEmpty();
        assertThat(descansoEm(COM_HORARIO_DE_VERAO).avaliarEscala(turnos))
                .extracting(Violacao::medido)
                .containsExactly(10L * 60);
    }

    @Test
    @DisplayName("as horas da semana seguem o tempo trabalhado de verdade")
    void horasDaSemana() {
        // Seis noites dão 42 horas; com a hora repetida de domingo são 43.
        List<ConfiguracaoRegra> regras = List.of(Cenario.regra(RegraId.HORAS_POR_SEMANA, Gravidade.BLOQUEIA, 42.0));
        List<Alocacao> noites = dias("ana", "2026-10-26", "2026-10-31", "N");

        assertThat(motor(SAO_PAULO, List.of(pessoa("ana")), TURNOS, regras).avaliarEscala(noites))
                .isEmpty();
        assertThat(motor(COM_HORARIO_DE_VERAO, List.of(pessoa("ana")), TURNOS, regras)
                        .avaliarEscala(noites))
                .extracting(Violacao::medido)
                .containsExactly(43L * 60);
    }
}
