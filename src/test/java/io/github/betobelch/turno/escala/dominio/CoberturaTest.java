package io.github.betobelch.turno.escala.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.betobelch.turno.regras.dominio.Alocacao;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class CoberturaTest {

    private static final LocalDate SEGUNDA = LocalDate.parse("2026-12-28");

    private static Cobertura.Necessidade precisa(String posto, int quantidade, String... habilidades) {
        return new Cobertura.Necessidade(posto, posto, "M", Set.of(DayOfWeek.MONDAY), quantidade, Set.of(habilidades));
    }

    private static Alocacao em(String posto, String pessoa) {
        return new Alocacao(pessoa, pessoa, SEGUNDA, "M", posto);
    }

    @Test
    @DisplayName("a sobra de um posto não esconde a falta de outro")
    void sobraEFalta() {
        List<Cobertura> dia = Cobertura.doDia(
                SEGUNDA,
                List.of(precisa("portaria", 1), precisa("patio", 2)),
                List.of(em("portaria", "ana"), em("portaria", "bia"), em("patio", "caio")),
                Map.of());

        assertThat(dia).singleElement().satisfies(c -> {
            assertThat(c.necessarios()).isEqualTo(3);
            assertThat(c.preenchidos()).isEqualTo(2);
            assertThat(c.faltam()).isEqualTo(1);
            assertThat(c.sobram()).isEqualTo(1);
        });
    }

    @Test
    @DisplayName("só conta quem tem a habilidade pedida")
    void habilidade() {
        List<Cobertura> dia = Cobertura.doDia(
                SEGUNDA,
                List.of(precisa("patio", 2, "cnh-d")),
                List.of(em("patio", "ana"), em("patio", "bia")),
                Map.of("ana", Set.of("cnh-d")));
        assertThat(dia).singleElement().extracting(Cobertura::faltam).isEqualTo(1);
    }

    @Test
    @DisplayName("ignora os dias em que não há necessidade")
    void outroDia() {
        assertThat(Cobertura.doDia(SEGUNDA.plusDays(1), List.of(precisa("patio", 1)), List.of(), Map.of()))
                .isEmpty();
    }
}
