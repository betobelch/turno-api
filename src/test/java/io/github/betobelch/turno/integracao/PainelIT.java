package io.github.betobelch.turno.integracao;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class PainelIT extends IntegracaoTest {

    @Test
    @DisplayName("às 10h de terça em São Paulo trabalham a manhã e o plantão, e falta gente à tarde")
    void hoje() {
        JsonNode painel = get(entrar(GESTORA), "/today").corpo();
        assertThat(painel.path("now").asString()).isEqualTo("2026-12-29T10:00:00-03:00");
        assertThat(painel.path("date").asString()).isEqualTo("2026-12-29");
        assertThat(painel.path("working").valueStream())
                .isNotEmpty()
                .allMatch(p -> p.path("shiftName").asString().equals("Manhã")
                        || p.path("shiftName").asString().equals("Plantão 12h"));
        assertThat(painel.path("nextStart").asString()).isEqualTo("2026-12-29T14:00:00-03:00");
        assertThat(painel.path("gaps").valueStream())
                .anyMatch(f -> f.path("shiftId").asString().equals("tarde")
                        && f.path("postName").asString().equals("Pátio"));
        assertThat(get(entrar(ADMIN), "/today?unitId=sul")
                        .corpo()
                        .path("working")
                        .valueStream())
                .allMatch(p -> p.path("employeeId").asString().startsWith("sul-"));
    }

    @Test
    @DisplayName("soma horas totais e noturnas por funcionário")
    void horas() {
        JsonNode linhas = get(entrar(GESTORA), "/reports/hours?from=2026-12-28&to=2027-01-03")
                .corpo();
        assertThat(linhas.size()).isEqualTo(12);
        // Bruna faz cinco noites: sete horas cada, com sete das oito horas de relógio na faixa noturna.
        JsonNode bruna = linhas.get(7);
        assertThat(bruna.path("employeeName").asString()).isEqualTo("Bruna Vidigal");
        assertThat(bruna.path("shifts").asInt()).isEqualTo(5);
        assertThat(bruna.path("workedMinutes").asInt()).isEqualTo(5 * 7 * 60);
        assertThat(bruna.path("nightMinutes").asInt()).isEqualTo(5 * 7 * 60);
    }

    @Test
    @DisplayName("rascunho não entra no relatório")
    void semRascunho() {
        assertThat(get(entrar(GESTORA), "/reports/hours?from=2027-01-11&to=2027-01-17")
                        .corpo()
                        .valueStream())
                .allMatch(l -> l.path("shifts").asInt() == 0);
    }

    @Test
    @DisplayName("exporta o mesmo relatório em CSV")
    void csv() {
        Resposta resposta = get(entrar(GESTORA), "/reports/hours.csv?from=2026-12-28&to=2027-01-03");
        assertThat(resposta.http().getContentType()).startsWith("text/csv");
        assertThat(resposta.http().getHeader("Content-Disposition")).contains("horas-2026-12-28-a-2027-01-03.csv");
        assertThat(resposta.texto().lines()).hasSize(13);
        assertThat(resposta.texto()).contains("Bruna Vidigal;Manobrista;Operação;5;35,0;35,0");
    }
}
