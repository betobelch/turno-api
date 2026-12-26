package io.github.betobelch.turno.integracao;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.betobelch.turno.comum.CodigoErro;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Stream;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.yaml.snakeyaml.Yaml;
import tools.jackson.databind.JsonNode;

/** O que o código publica em /v3/api-docs contra docs/openapi.yaml, o contrato que o front-end também segue. */
class ContratoIT extends IntegracaoTest {

    /** Record é "um dos cadastros"; Error é o ProblemDetail, conferido nos testes de cada recusa. */
    private static final Set<String> SEM_CLASSE = Set.of("Record", "Error", "DemoAccount");

    private static final String COLECAO = "{collection}";
    private static final List<String> COLECOES =
            List.of("units", "sectors", "posts", "skills", "employees", "shifts", "needs");

    @Autowired
    private MockMvc mvc;

    private JsonNode contrato;
    private JsonNode codigo;

    @BeforeEach
    void ler() throws Exception {
        contrato = json.valueToTree(new Yaml().load(lerContrato()));
        codigo = json.readTree(mvc.perform(MockMvcRequestBuilders.get("/v3/api-docs"))
                .andReturn()
                .getResponse()
                .getContentAsString());
    }

    private static String lerContrato() throws IOException {
        return Files.readString(Path.of("docs/openapi.yaml"));
    }

    /** "GET /schedule" para os nomes dos parâmetros de consulta. */
    private Map<String, Set<String>> rotas(JsonNode documento, String prefixo) {
        Map<String, Set<String>> rotas = new TreeMap<>();
        documento
                .path("paths")
                .propertyStream()
                .forEach(caminho -> caminho.getValue()
                        .propertyStream()
                        .filter(op -> !op.getKey().equals("parameters"))
                        .filter(op ->
                                !op.getValue().path("x-so-no").asString("").equals("simulador"))
                        .forEach(op -> {
                            Set<String> parametros = new TreeSet<>();
                            op.getValue()
                                    .path("parameters")
                                    .valueStream()
                                    .filter(p -> p.path("in").asString().equals("query"))
                                    .forEach(p -> parametros.add(p.path("name").asString()));
                            String rota = caminho.getKey().substring(prefixo.length());
                            Stream<String> expandidas = rota.contains(COLECAO)
                                    ? COLECOES.stream().map(c -> rota.replace(COLECAO, c))
                                    : Stream.of(rota);
                            expandidas.forEach(r -> rotas.put(op.getKey().toUpperCase() + " " + r, parametros));
                        }));
        return rotas;
    }

    private static Set<String> campos(JsonNode esquema) {
        return new TreeSet<>(esquema.path("properties").propertyNames());
    }

    private Set<String> valores(JsonNode documento, JsonNode propriedade) {
        JsonNode alvo = propriedade;
        if (propriedade.has("$ref")) {
            alvo = documento.at(propriedade.path("$ref").asString().substring(1));
        }
        Set<String> valores = new TreeSet<>();
        alvo.path("enum").valueStream().forEach(v -> valores.add(v.asString()));
        return valores;
    }

    @Test
    @DisplayName("as rotas e os parâmetros são os do contrato")
    void rotasIguais() {
        assertThat(rotas(codigo, "/api")).isEqualTo(rotas(contrato, ""));
    }

    @Test
    @DisplayName("cada formato tem os mesmos campos e os mesmos valores possíveis")
    void formatosIguais() {
        JsonNode doContrato = contrato.at("/components/schemas");
        JsonNode doCodigo = codigo.at("/components/schemas");
        SoftAssertions todas = new SoftAssertions();
        doContrato
                .propertyStream()
                .filter(e -> e.getValue().has("properties") && !SEM_CLASSE.contains(e.getKey()))
                .forEach(e -> {
                    JsonNode esquema = doCodigo.path(e.getKey());
                    todas.assertThat(campos(esquema)).as(e.getKey()).isEqualTo(campos(e.getValue()));
                    e.getValue()
                            .path("properties")
                            .propertyStream()
                            .forEach(p -> todas.assertThat(valores(
                                            codigo, esquema.path("properties").path(p.getKey())))
                                    .as(e.getKey() + "." + p.getKey())
                                    .isEqualTo(valores(contrato, p.getValue())));
                });
        todas.assertAll();
    }

    @Test
    @DisplayName("os códigos de erro do contrato são os que o servidor usa")
    void codigosDeErro() {
        Set<String> doServidor = new TreeSet<>(Set.of("internal", "simulated"));
        for (var c : CodigoErro.values()) {
            doServidor.add(c.codigo());
        }
        assertThat(valores(contrato, contrato.at("/components/schemas/Error/properties/code")))
                .isEqualTo(doServidor);
    }
}
