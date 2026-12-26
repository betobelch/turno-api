package io.github.betobelch.turno.painel.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.betobelch.turno.regras.dominio.Alocacao;
import io.github.betobelch.turno.regras.dominio.HorarioTurno;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PainelDominioTest {

    private static final ZoneId SAO_PAULO = ZoneId.of("America/Sao_Paulo");
    private static final HorarioTurno MANHA = turno("M", "06:00", "14:00");
    private static final HorarioTurno NOITE = turno("N", "22:00", "06:00");
    private static final HorasNoturnas FAIXA = new HorasNoturnas(LocalTime.of(22, 0), LocalTime.of(5, 0));
    private static final LocalDate DIA = LocalDate.parse("2026-12-31");

    private static HorarioTurno turno(String id, String inicio, String fim) {
        return new HorarioTurno(id, LocalTime.parse(inicio), LocalTime.parse(fim), 60);
    }

    private static Presenca em(String instante) {
        List<Alocacao> alocacoes = List.of(
                new Alocacao("1", "ana", DIA, "N", "portaria"),
                new Alocacao("2", "bia", DIA.plusDays(1), "M", "portaria"));
        return Presenca.em(Instant.parse(instante), alocacoes, Map.of("M", MANHA, "N", NOITE), SAO_PAULO);
    }

    @Test
    @DisplayName("às 2h de 1º de janeiro em São Paulo ainda trabalha quem entrou na véspera")
    void madrugada() {
        Presenca presenca = em("2027-01-01T05:00:00Z");
        assertThat(presenca.trabalhando())
                .extracting(i -> i.alocacao().funcionarioId())
                .containsExactly("ana");
        assertThat(presenca.proximos())
                .extracting(i -> i.alocacao().funcionarioId())
                .containsExactly("bia");
    }

    @Test
    @DisplayName("na troca de turno, às 6h em ponto, um sai e o outro entra")
    void trocaDeTurno() {
        Presenca presenca = em("2027-01-01T09:00:00Z");
        assertThat(presenca.trabalhando())
                .extracting(i -> i.alocacao().funcionarioId())
                .containsExactly("bia");
        assertThat(presenca.proximos()).isEmpty();
    }

    @Test
    @DisplayName("conta as horas noturnas do turno que vira a noite e da madrugada")
    void horasNoturnas() {
        assertThat(FAIXA.minutos(DIA, NOITE, SAO_PAULO)).isEqualTo(7 * 60);
        assertThat(FAIXA.minutos(DIA, MANHA, SAO_PAULO)).isZero();
        // Das 4h às 12h: a noite que começou na véspera cobre a primeira hora.
        assertThat(FAIXA.minutos(DIA, turno("X", "04:00", "12:00"), SAO_PAULO)).isEqualTo(60);
    }

    @Test
    @DisplayName("o CSV abre no Excel em português e não executa fórmulas")
    void csv() {
        String csv = Csv.gerar(List.of(List.of("Nome", "Horas"), List.of("=SOMA(A1)", 7.5), List.of("a;\"b\"", 1)));
        assertThat(csv).isEqualTo("\uFEFFNome;Horas\r\n'=SOMA(A1);7,5\r\n\"a;\"\"b\"\"\";1\r\n");
    }
}
