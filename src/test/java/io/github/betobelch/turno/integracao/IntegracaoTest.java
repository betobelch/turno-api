package io.github.betobelch.turno.integracao;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

import io.github.betobelch.turno.demo.CargaDemo;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * A API inteira sobre um PostgreSQL real, com a empresa de demonstração recriada antes de cada teste. O relógio marca
 * terça-feira, 29/12/2026, 10h em São Paulo, como nos testes do front-end.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles({"demo", "test"})
@Import({BancoDeTeste.class, IntegracaoTest.RelogioParado.class})
abstract class IntegracaoTest {

    static final LocalDate PUBLICADA = LocalDate.parse("2027-01-04");
    static final LocalDate RASCUNHO = LocalDate.parse("2027-01-11");
    static final LocalDate VAZIA = LocalDate.parse("2027-01-18");
    static final LocalDate FECHADA = LocalDate.parse("2026-12-21");

    static final String ADMIN = "admin@turno.example";
    static final String GESTORA = "gestora.norte@turno.example";
    static final String GESTORA_SUL = "gestora.sul@turno.example";
    static final String CAIO = "caio.nogueira@turno.example";

    @TestConfiguration(proxyBeanMethods = false)
    static class RelogioParado {

        @Bean
        @Primary
        Clock relogioParado() {
            return Clock.fixed(Instant.parse("2026-12-29T13:00:00Z"), ZoneOffset.UTC);
        }
    }

    /** Uma resposta com o corpo já lido. */
    record Resposta(int status, JsonNode corpo, String texto, MockHttpServletResponse http) {

        String codigo() {
            return corpo.path("code").asString();
        }
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private CargaDemo carga;

    @Autowired
    JdbcTemplate banco;

    @Autowired
    JsonMapper json;

    @BeforeEach
    void recriarDados() {
        banco.execute("truncate unidade, habilidade, modelo_turno, usuario, auditoria restart identity cascade");
        carga.run(null);
    }

    String entrar(String email) {
        return login(email).corpo().path("token").asString();
    }

    Resposta login(String email) {
        return post(null, "/auth/login", Map.of("email", email, "password", "turno-demo"));
    }

    Resposta get(String token, String caminho) {
        return pedir(HttpMethod.GET, token, caminho, null);
    }

    Resposta post(String token, String caminho, Object corpo) {
        return pedir(HttpMethod.POST, token, caminho, corpo);
    }

    Resposta put(String token, String caminho, Object corpo) {
        return pedir(HttpMethod.PUT, token, caminho, corpo);
    }

    Resposta delete(String token, String caminho) {
        return pedir(HttpMethod.DELETE, token, caminho, null);
    }

    Resposta pedir(HttpMethod metodo, String token, String caminho, Object corpo) {
        MockHttpServletRequestBuilder pedido = request(metodo, "/api" + caminho);
        if (token != null) {
            pedido.header("Authorization", "Bearer " + token);
        }
        if (corpo != null) {
            pedido.contentType(MediaType.APPLICATION_JSON)
                    .content(corpo instanceof String texto ? texto : json.writeValueAsString(corpo));
        }
        try {
            MockHttpServletResponse resposta = mvc.perform(pedido).andReturn().getResponse();
            String texto = resposta.getContentAsString(StandardCharsets.UTF_8);
            boolean temJson = resposta.getContentType() != null
                    && resposta.getContentType().contains("json");
            return new Resposta(
                    resposta.getStatus(), temJson ? json.readTree(texto) : json.nullNode(), texto, resposta);
        } catch (Exception erro) {
            throw new AssertionError(erro);
        }
    }

    // Escala ---------------------------------------------------------------------------------------------------------

    static Map<String, Object> turno(String id, String funcionario, LocalDate data, String modelo, String posto) {
        return Map.of("id", id, "employeeId", funcionario, "date", data.toString(), "shiftId", modelo, "postId", posto);
    }

    static Map<String, Object> mudanca(List<?> gravar, List<String> remover, Object... semanas) {
        return Map.of("upserts", gravar, "removals", remover, "weeks", List.of(semanas));
    }

    /** A semana como a pessoa a vê agora, para mandar de volta na gravação. */
    Map<String, Object> vista(String token, String setor, LocalDate semana) {
        Map<String, Object> vista = new HashMap<>();
        vista.put("sectorId", setor);
        vista.put("weekStart", semana.toString());
        vista.put("version", null);
        for (JsonNode s : get(token, "/schedule?from=%s&to=%s".formatted(semana, semana.plusDays(6)))
                .corpo()
                .path("weeks")) {
            if (s.path("sectorId").asString().equals(setor)) {
                vista.put("version", s.path("version").asLong());
            }
        }
        return vista;
    }

    long turnosNoBanco(String id) {
        return banco.queryForObject("select count(*) from atribuicao where id = ?", Long.class, id);
    }
}
