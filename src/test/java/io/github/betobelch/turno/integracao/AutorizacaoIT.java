package io.github.betobelch.turno.integracao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.JsonNode;

/** Cada perfil fora do seu alcance. O bloqueio é do servidor, com ou sem interface. */
class AutorizacaoIT extends IntegracaoTest {

    @Autowired
    private MockMvc mvc;

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource({
        "GET, /employees",
        "GET, /employees/norte-operacao-02",
        "GET, /schedule/issues?sectorId=norte-operacao&weekStart=2027-01-04",
        "GET, /schedule/coverage?sectorId=norte-operacao&weekStart=2027-01-04",
        "GET, /today",
        "GET, /reports/hours?from=2026-12-01&to=2026-12-31",
        "GET, /reports/hours.csv?from=2026-12-01&to=2026-12-31",
        "GET, /audit",
        "DELETE, /employees/norte-operacao-01"
    })
    @DisplayName("funcionário não acessa o que é da gestão")
    void funcionario(String metodo, String caminho) {
        Resposta resposta = pedir(HttpMethod.valueOf(metodo), entrar(CAIO), caminho, null);
        assertThat(resposta.status()).isEqualTo(403);
        assertThat(resposta.codigo()).isEqualTo("forbidden");
    }

    @Test
    @DisplayName("funcionário não altera nem publica escala")
    void funcionarioNaoGrava() {
        String caio = entrar(CAIO);
        Map<String, Object> semana = Map.of("sectorId", "norte-operacao", "weekStart", RASCUNHO, "version", 0);
        assertThat(post(caio, "/schedule/changes", mudanca(List.of(), List.of("a"), semana))
                        .status())
                .isEqualTo(403);
        assertThat(post(caio, "/schedule/validate", Map.of("upserts", List.of(), "removals", List.of()))
                        .status())
                .isEqualTo(403);
        assertThat(post(caio, "/schedule/publish", Map.of("weeks", List.of(semana)))
                        .status())
                .isEqualTo(403);
    }

    @Test
    @DisplayName("funcionário só recebe a escala publicada do próprio setor")
    void escalaDoSetor() {
        Resposta resposta = get(entrar(CAIO), "/schedule?from=2026-12-21&to=2027-01-24");
        assertThat(resposta.corpo().path("assignments").valueStream())
                .isNotEmpty()
                .allMatch(a -> a.path("employeeId").asString().startsWith("norte-operacao-"))
                .allMatch(a -> a.path("date").asString().compareTo("2027-01-11") < 0);
        assertThat(resposta.corpo().path("weeks").valueStream())
                .noneMatch(s -> s.path("status").asString().equals("draft"));
        assertThat(get(entrar(CAIO), "/schedule?from=2026-12-21&to=2027-01-24&unitId=sul")
                        .corpo()
                        .path("assignments")
                        .size())
                .isZero();
    }

    @Test
    @DisplayName("dos colegas, o funcionário vê só nome, cargo, setor e posto")
    void catalogoDoFuncionario() {
        JsonNode catalogo = get(entrar(CAIO), "/catalog").corpo();
        assertThat(catalogo.path("employees").size()).isEqualTo(12);
        assertThat(catalogo.path("rules").size()).isZero();
        for (JsonNode pessoa : catalogo.path("employees")) {
            boolean ehCaio = pessoa.path("id").asString().equals("norte-operacao-01");
            assertThat(pessoa.path("skillIds").isEmpty()).isEqualTo(!ehCaio);
            assertThat(pessoa.path("unavailabilities").isEmpty()).isTrue();
        }
    }

    @Test
    @DisplayName("gestor fica limitado aos próprios setores")
    void gestorDeOutroSetor() {
        String gestora = entrar(GESTORA);
        assertThat(get(gestora, "/employees").http().getHeader("X-Total-Count")).isEqualTo("12");
        assertThat(get(gestora, "/employees/sul-operacao-01").status()).isEqualTo(404);
        assertThat(get(gestora, "/schedule/issues?sectorId=sul-operacao&weekStart=2027-01-11")
                        .status())
                .isEqualTo(403);
        assertThat(get(gestora, "/reports/hours?from=2026-12-01&to=2026-12-31&sectorId=sul-operacao")
                        .status())
                .isEqualTo(403);
        assertThat(get(gestora, "/schedule?from=2026-12-28&to=2027-01-03")
                        .corpo()
                        .path("assignments")
                        .valueStream())
                .allMatch(a -> a.path("employeeId").asString().startsWith("norte-operacao-"));

        Map<String, Object> semana = vista(entrar(ADMIN), "sul-operacao", RASCUNHO);
        Map<String, Object> turno = turno("x", "sul-operacao-01", VAZIA, "manha", "sul-patio");
        assertThat(post(gestora, "/schedule/changes", mudanca(List.of(turno), List.of(), semana))
                        .status())
                .isEqualTo(403);
        String doSul = "a-sul-operacao-01-2027-01-11";
        assertThat(post(gestora, "/schedule/changes", mudanca(List.of(), List.of(doSul), semana))
                        .status())
                .isEqualTo(403);
        assertThat(turnosNoBanco(doSul)).isOne();
        // Reaproveitar o id de um turno de outro setor também não o tira de lá.
        Map<String, Object> roubo = turno(doSul, "norte-operacao-01", VAZIA, "manha", "norte-patio");
        assertThat(post(gestora, "/schedule/changes", mudanca(List.of(roubo), List.of(), semana))
                        .status())
                .isEqualTo(403);
        assertThat(post(gestora, "/schedule/publish", Map.of("weeks", List.of(semana)))
                        .status())
                .isEqualTo(403);
    }

    @Test
    @DisplayName("gestor de dois setores alcança os dois e não cadastra")
    void gestoraDoSul() {
        String helena = entrar(GESTORA_SUL);
        assertThat(get(helena, "/auth/me").corpo().path("sectorIds").size()).isEqualTo(2);
        assertThat(get(helena, "/employees").http().getHeader("X-Total-Count")).isEqualTo("20");
        assertThat(post(helena, "/skills", Map.of("name", "Nova")).status()).isEqualTo(403);
        assertThat(get(helena, "/audit").corpo().path("total").asInt()).isZero();
    }

    @Test
    @DisplayName("o navegador só chama a API a partir das origens configuradas")
    void cors() throws Exception {
        for (String origem : List.of("http://localhost:4200", "http://outra.example")) {
            var resposta = mvc.perform(options("/api/auth/login")
                            .header("Origin", origem)
                            .header("Access-Control-Request-Method", "POST")
                            .header("Access-Control-Request-Headers", "content-type"))
                    .andReturn()
                    .getResponse();
            assertThat(resposta.getHeader("Access-Control-Allow-Origin"))
                    .isEqualTo(origem.contains("4200") ? origem : null);
        }
    }
}
