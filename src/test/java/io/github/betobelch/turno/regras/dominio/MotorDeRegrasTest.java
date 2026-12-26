package io.github.betobelch.turno.regras.dominio;

import static io.github.betobelch.turno.regras.dominio.Cenario.REGRAS;
import static io.github.betobelch.turno.regras.dominio.Cenario.SAO_PAULO;
import static io.github.betobelch.turno.regras.dominio.Cenario.TURNOS;
import static io.github.betobelch.turno.regras.dominio.Cenario.dias;
import static io.github.betobelch.turno.regras.dominio.Cenario.motor;
import static io.github.betobelch.turno.regras.dominio.Cenario.pessoa;
import static io.github.betobelch.turno.regras.dominio.Cenario.so;
import static io.github.betobelch.turno.regras.dominio.Cenario.trabalho;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Os casos de engine.spec.ts. */
class MotorDeRegrasTest {

    private final MotorDeRegras motor = motor();

    /** Coloca o turno na célula: sai o que estava nela e o turno de origem, quando é um movimento. */
    private static MotorDeRegras.Resultado colocar(
            MotorDeRegras motor, List<Alocacao> antes, Alocacao nova, String movido) {
        List<Alocacao> depois = new ArrayList<>(antes.stream()
                .filter(a -> !a.data().equals(nova.data()) && !a.id().equals(movido))
                .toList());
        depois.add(nova);
        return motor.conferirMudanca(antes, depois, List.of(nova.funcionarioId()));
    }

    @Nested
    @DisplayName("colocar um turno")
    class Colocar {

        @Test
        @DisplayName("explica por que o turno não pode ser solto")
        void explica() {
            var resultado = colocar(
                    motor, List.of(trabalho("ana", "2026-12-28", "T")), trabalho("ana", "2026-12-29", "M"), null);
            assertThat(resultado.permitido()).isFalse();
            assertThat(resultado.violacoes()).extracting(Violacao::regra).containsExactly(RegraId.DESCANSO_MINIMO);
        }

        @Test
        @DisplayName("deixa soltar quando a regra só alerta")
        void soAlerta() {
            var resultado = colocar(
                    motor, dias("ana", "2026-12-28", "2026-12-31", "P"), trabalho("ana", "2027-01-01", "P"), null);
            assertThat(resultado.permitido()).isTrue();
            assertThat(resultado.violacoes()).extracting(Violacao::regra).containsExactly(RegraId.HORAS_POR_SEMANA);
        }

        @Test
        @DisplayName("não conta o turno de origem ao mover")
        void mover() {
            Alocacao segunda = trabalho("ana", "2026-12-28", "T");
            Alocacao movido = new Alocacao(segunda.id(), "ana", LocalDate.parse("2026-12-29"), "T", "portaria");
            assertThat(colocar(motor, List.of(segunda), movido, segunda.id()).violacoes())
                    .isEmpty();
        }

        @Test
        @DisplayName("substitui o turno que já está na célula")
        void substituir() {
            assertThat(colocar(
                                    motor,
                                    List.of(trabalho("ana", "2026-12-28", "M")),
                                    trabalho("ana", "2026-12-28", "P"),
                                    null)
                            .violacoes())
                    .isEmpty();
        }

        @Test
        @DisplayName("não culpa a mudança por um problema antigo, mas acusa se ela piorar")
        void problemaAntigo() {
            MotorDeRegras seguidos = so(RegraId.DIAS_SEGUIDOS);
            List<Alocacao> oito = dias("ana", "2026-12-28", "2027-01-04", "M");

            assertThat(colocar(seguidos, oito, trabalho("ana", "2027-01-10", "M"), null)
                            .violacoes())
                    .isEmpty();
            assertThat(colocar(seguidos, oito, trabalho("ana", "2027-01-05", "M"), null)
                            .violacoes())
                    .extracting(Violacao::excesso)
                    .containsExactly(3L);
            // Tirar o primeiro dia da sequência melhora a situação, embora ela passe a começar depois.
            Alocacao primeiro = oito.getFirst();
            Alocacao movido = new Alocacao(primeiro.id(), "ana", LocalDate.parse("2027-01-12"), "M", "portaria");
            assertThat(colocar(seguidos, oito, movido, primeiro.id()).violacoes())
                    .isEmpty();
        }
    }

    @Nested
    @DisplayName("trocar turnos")
    class Trocar {

        private final Alocacao daAna = trabalho("ana", "2026-12-29", "M");
        private final Alocacao daBia = trabalho("bia", "2026-12-30", "M");
        private final Troca troca = new Troca("ana", daAna.id(), "bia", daBia.id());
        private final Troca oferta = new Troca("ana", daAna.id(), "bia", null);

        @Test
        @DisplayName("aprova a troca que não fere nenhuma regra e troca os donos")
        void semProblema() {
            assertThat(motor.conferirTroca(List.of(daAna, daBia), troca).violacoes())
                    .isEmpty();
            assertThat(troca.aplicar(List.of(daAna, daBia)))
                    .extracting(Alocacao::funcionarioId)
                    .containsExactly("bia", "ana");
        }

        @Test
        @DisplayName("acusa o descanso do colega que recebe o turno")
        void colega() {
            var resultado = motor.conferirTroca(List.of(daAna, trabalho("bia", "2026-12-28", "T")), oferta);
            assertThat(resultado.permitido()).isFalse();
            assertThat(resultado.violacoes()).singleElement().satisfies(v -> {
                assertThat(v.regra()).isEqualTo(RegraId.DESCANSO_MINIMO);
                assertThat(v.funcionarioId()).isEqualTo("bia");
            });
        }

        @Test
        @DisplayName("acusa quem pediu quando o problema é do lado dele")
        void solicitante() {
            var resultado = motor.conferirTroca(List.of(daAna, daBia, trabalho("ana", "2026-12-30", "P")), troca);
            assertThat(resultado.violacoes()).singleElement().satisfies(v -> {
                assertThat(v.regra()).isEqualTo(RegraId.SOBREPOSICAO);
                assertThat(v.funcionarioId()).isEqualTo("ana");
            });
        }

        @Test
        @DisplayName("confere habilidade e indisponibilidade de quem assume")
        void quemAssume() {
            LocalDate dia = LocalDate.parse("2026-12-29");
            Pessoa bia = new Pessoa("bia", "setor", Set.of(), Set.of(), List.of(new Pessoa.PeriodoBloqueado(dia, dia)));
            MotorDeRegras custom = motor(SAO_PAULO, List.of(pessoa("ana", "cnh-d"), bia), TURNOS, REGRAS);
            Alocacao noPatio = trabalho("ana", "2026-12-29", "M", "patio");

            assertThat(custom.conferirTroca(List.of(noPatio), new Troca("ana", noPatio.id(), "bia", null))
                            .violacoes())
                    .extracting(Violacao::regra)
                    .containsExactlyInAnyOrder(RegraId.HABILIDADE_OBRIGATORIA, RegraId.INDISPONIBILIDADE);
        }
    }

    @Test
    @DisplayName("avalia a escala inteira em ordem de data")
    void escalaInteira() {
        assertThat(motor.avaliarEscala(List.of(
                        trabalho("bia", "2027-01-05", "T"),
                        trabalho("bia", "2027-01-06", "M"),
                        trabalho("ana", "2026-12-28", "T"),
                        trabalho("ana", "2026-12-29", "M"))))
                .extracting(v -> v.data().toString())
                .containsExactly("2026-12-29", "2027-01-06");
    }

    @Test
    @DisplayName("ignora pessoa e modelo de turno que não existem")
    void desconhecidos() {
        assertThat(motor.avaliarPessoa("ninguem", dias("ninguem", "2026-12-28", "2027-01-08", "M")))
                .isEmpty();
        assertThat(motor.avaliarPessoa("ana", dias("ana", "2026-12-28", "2027-01-08", "X")))
                .isEmpty();
    }
}
