package io.github.betobelch.turno.regras.dominio;

import static io.github.betobelch.turno.regras.dominio.Cenario.SAO_PAULO;
import static io.github.betobelch.turno.regras.dominio.Cenario.TURNOS;
import static io.github.betobelch.turno.regras.dominio.Cenario.apenas;
import static io.github.betobelch.turno.regras.dominio.Cenario.dias;
import static io.github.betobelch.turno.regras.dominio.Cenario.motor;
import static io.github.betobelch.turno.regras.dominio.Cenario.pessoa;
import static io.github.betobelch.turno.regras.dominio.Cenario.regra;
import static io.github.betobelch.turno.regras.dominio.Cenario.so;
import static io.github.betobelch.turno.regras.dominio.Cenario.trabalho;
import static io.github.betobelch.turno.regras.dominio.Cenario.turno;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Os casos de rules.spec.ts. 28/12/2026 é uma segunda-feira. */
class RegrasTest {

    private static List<Alocacao> juntar(List<Alocacao> primeiras, Alocacao... outras) {
        return Stream.concat(primeiras.stream(), Stream.of(outras)).toList();
    }

    @Nested
    @DisplayName("descanso mínimo entre jornadas")
    class DescansoMinimo {

        private final MotorDeRegras motor = so(RegraId.DESCANSO_MINIMO);

        @Test
        @DisplayName("acusa tarde seguida de manhã: 8 horas")
        void tardeEManha() {
            List<Violacao> achadas = motor.avaliarPessoa(
                    "ana", List.of(trabalho("ana", "2026-12-28", "T"), trabalho("ana", "2026-12-29", "M")));

            assertThat(achadas).singleElement().satisfies(v -> {
                assertThat(v.regra()).isEqualTo(RegraId.DESCANSO_MINIMO);
                assertThat(v.gravidade()).isEqualTo(Gravidade.BLOQUEIA);
                assertThat(v.data()).isEqualTo("2026-12-29");
                assertThat(v.outraData()).isEqualTo("2026-12-28");
                assertThat(v.medido()).isEqualTo(480);
                assertThat(v.limite()).isEqualTo(660);
                assertThat(v.excesso()).isEqualTo(180);
                assertThat(v.mensagem())
                        .isEqualTo("Descanso de 8h entre o turno de 28/12 e o de 29/12. O mínimo é 11h.");
            });
        }

        @Test
        @DisplayName("aceita o descanso exato e recusa um minuto a menos")
        void limiteExato() {
            List<HorarioTurno> turnos = new ArrayList<>(TURNOS);
            turnos.add(turno("E", "01:00", "05:00", 0));
            turnos.add(turno("F", "00:59", "05:00", 0));
            MotorDeRegras custom = motor(SAO_PAULO, List.of(pessoa("ana")), turnos, apenas(RegraId.DESCANSO_MINIMO));
            Alocacao manha = trabalho("ana", "2026-12-28", "M");

            assertThat(custom.avaliarPessoa("ana", List.of(manha, trabalho("ana", "2026-12-29", "E"))))
                    .isEmpty();
            assertThat(custom.avaliarPessoa("ana", List.of(manha, trabalho("ana", "2026-12-29", "F"))))
                    .singleElement()
                    .satisfies(v -> assertThat(v.mensagem()).contains("10h59"));
        }

        @Test
        @DisplayName("conta a partir do fim real do turno da noite, no dia seguinte")
        void turnoDaNoite() {
            Alocacao noite = trabalho("ana", "2026-12-28", "N");

            assertThat(motor.avaliarPessoa("ana", List.of(noite, trabalho("ana", "2026-12-29", "T"))))
                    .extracting(Violacao::medido)
                    .containsExactly(480L);
            assertThat(motor.avaliarPessoa("ana", List.of(noite, trabalho("ana", "2026-12-29", "N"))))
                    .isEmpty();
            assertThat(motor.avaliarPessoa("ana", List.of(noite, trabalho("ana", "2026-12-30", "M"))))
                    .isEmpty();
        }

        @Test
        @DisplayName("funciona na virada do mês e do ano")
        void viradaDoAno() {
            assertThat(motor.avaliarPessoa(
                            "ana", List.of(trabalho("ana", "2026-12-31", "N"), trabalho("ana", "2027-01-01", "M"))))
                    .singleElement()
                    .satisfies(v -> {
                        assertThat(v.medido()).isZero();
                        assertThat(v.data()).isEqualTo("2027-01-01");
                        assertThat(v.outraData()).isEqualTo("2026-12-31");
                    });
        }
    }

    @Nested
    @DisplayName("folga semanal")
    class FolgaSemanal {

        private final MotorDeRegras motor = so(RegraId.FOLGA_SEMANAL);

        @Test
        @DisplayName("acusa sete dias de trabalho sem 24 horas seguidas")
        void semFolga() {
            // A segunda seguinte também tem turno, então não sobra uma pausa longa no domingo.
            assertThat(motor.avaliarPessoa("ana", dias("ana", "2026-12-28", "2027-01-04", "M")))
                    .singleElement()
                    .satisfies(v -> {
                        assertThat(v.medido()).isEqualTo(960);
                        assertThat(v.limite()).isEqualTo(1440);
                        assertThat(v.data()).isEqualTo("2027-01-03");
                    });
        }

        @Test
        @DisplayName("aceita um dia livre no meio da semana")
        void diaLivre() {
            List<Alocacao> semana = dias("ana", "2026-12-28", "2027-01-04", "M").stream()
                    .filter(a -> !a.data().equals(LocalDate.parse("2026-12-31")))
                    .toList();
            assertThat(motor.avaliarPessoa("ana", semana)).isEmpty();
        }

        @Test
        @DisplayName("conta inteira a folga que começa no domingo e termina na outra semana")
        void folgaNaVirada() {
            // Noites de segunda a sábado: sai domingo às 6h e só volta na segunda às 22h.
            List<Alocacao> noites =
                    juntar(dias("ana", "2026-12-28", "2027-01-02", "N"), trabalho("ana", "2027-01-04", "N"));
            assertThat(motor.avaliarPessoa("ana", noites)).isEmpty();
        }

        @Test
        @DisplayName("não aproveita a folga da semana anterior")
        void folgaAnterior() {
            List<Alocacao> turnos =
                    juntar(dias("ana", "2026-12-28", "2027-01-04", "M"), trabalho("ana", "2026-12-26", "M"));
            assertThat(motor.avaliarPessoa("ana", turnos)).hasSize(1);
        }
    }

    @Nested
    @DisplayName("limite de horas por semana")
    class HorasPorSemana {

        private final MotorDeRegras motor = so(RegraId.HORAS_POR_SEMANA);

        @Test
        @DisplayName("desconta o intervalo: seis manhãs dão 42 horas e cabem no limite")
        void descontaIntervalo() {
            assertThat(motor.avaliarPessoa("ana", dias("ana", "2026-12-28", "2027-01-02", "M")))
                    .isEmpty();
        }

        @Test
        @DisplayName("aponta o dia em que o limite estoura")
        void apontaODia() {
            assertThat(motor.avaliarPessoa("ana", dias("ana", "2026-12-28", "2027-01-01", "P")))
                    .singleElement()
                    .satisfies(v -> {
                        assertThat(v.data()).isEqualTo("2027-01-01");
                        assertThat(v.medido()).isEqualTo(55 * 60);
                        assertThat(v.limite()).isEqualTo(44 * 60);
                        assertThat(v.gravidade()).isEqualTo(Gravidade.ALERTA);
                    });
        }

        @Test
        @DisplayName("separa as semanas, mesmo quando o mês muda no meio")
        void separaSemanas() {
            List<Alocacao> turnos =
                    juntar(dias("ana", "2026-12-31", "2027-01-03", "P"), trabalho("ana", "2027-01-04", "P"));
            assertThat(motor.avaliarPessoa("ana", turnos)).isEmpty();
        }
    }

    @Nested
    @DisplayName("limite de dias seguidos")
    class DiasSeguidos {

        private final MotorDeRegras motor = so(RegraId.DIAS_SEGUIDOS);

        @Test
        @DisplayName("aceita seis e acusa o sétimo, atravessando semana, mês e ano")
        void setimoDia() {
            assertThat(motor.avaliarPessoa("ana", dias("ana", "2026-12-29", "2027-01-03", "M")))
                    .isEmpty();
            assertThat(motor.avaliarPessoa("ana", dias("ana", "2026-12-29", "2027-01-05", "M")))
                    .singleElement()
                    .satisfies(v -> {
                        assertThat(v.data()).isEqualTo("2027-01-04");
                        assertThat(v.medido()).isEqualTo(8);
                        assertThat(v.limite()).isEqualTo(6);
                        assertThat(v.excesso()).isEqualTo(2);
                    });
        }

        @Test
        @DisplayName("recomeça a contagem depois de uma folga")
        void recomeca() {
            List<Alocacao> turnos = juntar(
                    dias("ana", "2026-12-28", "2026-12-31", "M"),
                    dias("ana", "2027-01-02", "2027-01-07", "M").toArray(Alocacao[]::new));
            assertThat(motor.avaliarPessoa("ana", turnos)).isEmpty();
        }

        @Test
        @DisplayName("dois turnos no mesmo dia contam como um dia")
        void mesmoDia() {
            List<Alocacao> turnos =
                    juntar(dias("ana", "2026-12-28", "2027-01-02", "M"), trabalho("ana", "2026-12-28", "N"));
            assertThat(motor.avaliarPessoa("ana", turnos)).isEmpty();
        }
    }

    @Test
    @DisplayName("habilidade obrigatória: só fica no posto quem tem")
    void habilidadeObrigatoria() {
        MotorDeRegras motor = motor(
                SAO_PAULO,
                List.of(pessoa("ana", "cnh-d"), pessoa("bia")),
                TURNOS,
                apenas(RegraId.HABILIDADE_OBRIGATORIA));

        assertThat(motor.avaliarPessoa("ana", List.of(trabalho("ana", "2026-12-28", "M", "patio"))))
                .isEmpty();
        assertThat(motor.avaliarPessoa("bia", List.of(trabalho("bia", "2026-12-28", "M", "portaria"))))
                .isEmpty();
        assertThat(motor.avaliarPessoa("bia", List.of(trabalho("bia", "2026-12-28", "M", "patio"))))
                .singleElement()
                .satisfies(v -> {
                    assertThat(v.habilidadesFaltantes()).containsExactly("cnh-d");
                    assertThat(v.mensagem()).isEqualTo("O posto de 28/12 exige: Habilitação D.");
                });
    }

    @Nested
    @DisplayName("funcionário indisponível")
    class Indisponivel {

        private final MotorDeRegras motor = motor(
                SAO_PAULO,
                List.of(
                        new Pessoa(
                                "ana",
                                "setor",
                                Set.of(),
                                Set.of(),
                                List.of(new Pessoa.PeriodoBloqueado(
                                        LocalDate.parse("2027-01-01"), LocalDate.parse("2027-01-10")))),
                        new Pessoa("bia", "setor", Set.of(), Set.of(DayOfWeek.SUNDAY), List.of())),
                TURNOS,
                apenas(RegraId.INDISPONIBILIDADE));

        private List<Violacao> em(String pessoa, String data, String turno) {
            return motor.avaliarPessoa(pessoa, List.of(trabalho(pessoa, data, turno)));
        }

        @Test
        @DisplayName("bloqueia do primeiro ao último dia do período")
        void periodo() {
            assertThat(em("ana", "2026-12-31", "M")).isEmpty();
            assertThat(em("ana", "2027-01-01", "M")).hasSize(1);
            assertThat(em("ana", "2027-01-10", "M")).hasSize(1);
            assertThat(em("ana", "2027-01-11", "M")).isEmpty();
        }

        @Test
        @DisplayName("bloqueia o turno da noite da véspera, que invade o período")
        void vespera() {
            assertThat(em("ana", "2026-12-31", "N")).singleElement().satisfies(v -> {
                assertThat(v.data()).isEqualTo("2026-12-31");
                assertThat(v.outraData()).isEqualTo("2027-01-01");
            });
        }

        @Test
        @DisplayName("respeita a folga fixa pelo dia em que o turno começa")
        void folgaFixa() {
            assertThat(em("bia", "2027-01-03", "M")).hasSize(1);
            assertThat(em("bia", "2027-01-02", "N")).isEmpty();
        }
    }

    @Nested
    @DisplayName("configuração por unidade")
    class Configuracao {

        private final List<Alocacao> par =
                List.of(trabalho("ana", "2026-12-28", "T"), trabalho("ana", "2026-12-29", "M"));

        private List<Violacao> com(ConfiguracaoRegra configuracao) {
            return motor(SAO_PAULO, List.of(pessoa("ana")), TURNOS, List.of(configuracao))
                    .avaliarEscala(par);
        }

        @Test
        @DisplayName("ignora regra desligada e respeita gravidade e parâmetro")
        void parametros() {
            RegraId descanso = RegraId.DESCANSO_MINIMO;
            assertThat(com(new ConfiguracaoRegra(descanso, false, Gravidade.BLOQUEIA, 11.0)))
                    .isEmpty();
            assertThat(com(regra(descanso, Gravidade.BLOQUEIA, 8.0))).isEmpty();
            assertThat(com(regra(descanso, Gravidade.ALERTA, 11.0)))
                    .extracting(Violacao::gravidade)
                    .containsExactly(Gravidade.ALERTA);
        }

        @Test
        @DisplayName("não aplica as regras de outra unidade")
        void outraUnidade() {
            MotorDeRegras motor = new MotorDeRegras(new ContextoRegras(
                    SAO_PAULO, List.of(pessoa("ana")), TURNOS, Map.of(), Map.of(), Map.of("outro", Cenario.REGRAS)));
            assertThat(motor.avaliarEscala(par)).isEmpty();
        }

        @Test
        @DisplayName("sempre acusa turnos sobrepostos, mesmo sem nenhuma regra ligada")
        void sobreposicao() {
            MotorDeRegras motor = motor(SAO_PAULO, List.of(pessoa("ana")), TURNOS, List.of());
            assertThat(motor.avaliarEscala(
                            List.of(trabalho("ana", "2026-12-28", "M"), trabalho("ana", "2026-12-28", "P"))))
                    .singleElement()
                    .satisfies(v -> {
                        assertThat(v.regra()).isEqualTo(RegraId.SOBREPOSICAO);
                        assertThat(v.gravidade()).isEqualTo(Gravidade.BLOQUEIA);
                        assertThat(v.excesso()).isEqualTo(420);
                    });
        }
    }
}
