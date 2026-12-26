package io.github.betobelch.turno.integracao;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import tools.jackson.databind.JsonNode;

class CadastrosIT extends IntegracaoTest {

    private static Map<String, Object> funcionario() {
        return new HashMap<>(Map.of(
                "name",
                "Nova Pessoa",
                "role",
                "Porteiro",
                "sectorId",
                "norte-operacao",
                "defaultPostId",
                "norte-portaria",
                "weeklyHours",
                44,
                "skillIds",
                List.of("socorros"),
                "fixedDaysOff",
                List.of(0),
                "unavailabilities",
                List.of(Map.of("id", "i", "from", "2027-02-01", "to", "2027-02-10"))));
    }

    @Test
    @DisplayName("pagina, ordena e informa o total")
    void pagina() {
        String admin = entrar(ADMIN);
        Resposta pagina = get(admin, "/employees?size=5&page=1&sort=name,desc");
        assertThat(pagina.http().getHeader("X-Total-Count")).isEqualTo("40");
        assertThat(pagina.corpo().size()).isEqualTo(5);
        List<String> nomes =
                pagina.corpo().valueStream().map(f -> f.path("name").asString()).toList();
        List<String> primeira = get(admin, "/employees?size=5&sort=name,desc")
                .corpo()
                .valueStream()
                .map(f -> f.path("name").asString())
                .toList();
        assertThat(nomes).doesNotContainAnyElementsOf(primeira);
    }

    @ParameterizedTest
    @CsvSource({"livia, 1", "LÍVIA, 1", "mecanico, 10", "100%, 0"})
    @DisplayName("busca sem diferenciar maiúsculas nem acentos, por nome ou cargo")
    void busca(String termo, int esperados) {
        // O sinal de porcentagem é texto, não curinga.
        Resposta resposta = get(entrar(ADMIN), "/employees?q=" + termo.replace("%", "%25"));
        assertThat(resposta.corpo().size()).isEqualTo(esperados);
    }

    @Test
    @DisplayName("filtra por setor, posto e unidade")
    void filtra() {
        String admin = entrar(ADMIN);
        assertThat(get(admin, "/employees?sectorId=norte-operacao").corpo().size())
                .isEqualTo(12);
        assertThat(get(admin, "/employees?unitId=sul").corpo().size()).isEqualTo(20);
        assertThat(get(admin, "/sectors?unitId=sul").corpo().size()).isEqualTo(2);
        assertThat(get(admin, "/needs?postId=norte-portaria").corpo().valueStream())
                .isNotEmpty()
                .allMatch(n -> n.path("postId").asString().equals("norte-portaria"));
    }

    @Test
    @DisplayName("recusa ordenação por campo que não existe")
    void ordenacaoInvalida() {
        Resposta resposta = get(entrar(ADMIN), "/employees?sort=senha");
        assertThat(resposta.status()).isEqualTo(422);
        assertThat(resposta.corpo().at("/errors/0/field").asString()).isEqualTo("sort");
    }

    @Test
    @DisplayName("cria, altera e exclui, com os valores antigos e novos na auditoria")
    void ciclo() {
        String admin = entrar(ADMIN);
        JsonNode criado = post(admin, "/employees", funcionario()).corpo();
        String id = criado.path("id").asString();
        assertThat(criado.at("/unavailabilities/0/from").asString()).isEqualTo("2027-02-01");

        Map<String, Object> novo = funcionario();
        novo.put("weeklyHours", 36);
        novo.put("skillIds", List.of());
        assertThat(put(admin, "/employees/" + id, novo).status()).isEqualTo(200);
        assertThat(get(admin, "/employees/" + id).corpo().path("weeklyHours").asInt())
                .isEqualTo(36);

        JsonNode registro = get(admin, "/audit?group=catalog").corpo().at("/items/0");
        assertThat(registro.path("action").asString()).isEqualTo("catalog.updated");
        assertThat(registro.path("actorName").asString()).isEqualTo("Otávio Lemos");
        assertThat(registro.at("/before/weeklyHours").asInt()).isEqualTo(44);
        assertThat(registro.at("/after/weeklyHours").asInt()).isEqualTo(36);

        assertThat(delete(admin, "/employees/" + id).status()).isEqualTo(200);
        assertThat(get(admin, "/employees/" + id).codigo()).isEqualTo("not_found");
    }

    @Test
    @DisplayName("diz quais campos estão inválidos")
    void camposInvalidos() {
        Map<String, Object> ruim = funcionario();
        ruim.put("name", " ");
        ruim.put("weeklyHours", 200);
        ruim.put("unavailabilities", List.of(Map.of("id", "i", "from", "2027-02-10", "to", "2027-02-01")));
        Resposta resposta = post(entrar(ADMIN), "/employees", ruim);
        assertThat(resposta.status()).isEqualTo(422);
        assertThat(resposta.codigo()).isEqualTo("invalid");
        assertThat(resposta.corpo().path("errors").valueStream())
                .extracting(e -> e.path("field").asString())
                .contains("name", "weeklyHours")
                .hasSize(3);
    }

    @Test
    @DisplayName("não aceita o motivo de um afastamento")
    void semMotivo() {
        Map<String, Object> comMotivo = funcionario();
        comMotivo.put(
                "unavailabilities",
                List.of(Map.of("id", "i", "from", "2027-02-01", "to", "2027-02-10", "reason", "x")));
        Resposta resposta = post(entrar(ADMIN), "/employees", comMotivo);
        assertThat(resposta.status()).isEqualTo(400);
        assertThat(resposta.corpo().at("/errors/0/field").asString()).isEqualTo("unavailabilities[0].reason");
    }

    @Test
    @DisplayName("recusa referência inexistente e posto de outro setor")
    void referencias() {
        String admin = entrar(ADMIN);
        assertThat(post(admin, "/sectors", Map.of("name", "X", "unitId", "nenhuma"))
                        .status())
                .isEqualTo(422);
        Map<String, Object> outro = funcionario();
        outro.put("defaultPostId", "sul-portaria");
        assertThat(post(admin, "/employees", outro)
                        .corpo()
                        .at("/errors/0/field")
                        .asString())
                .isEqualTo("defaultPostId");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "/units/norte",
                "/sectors/norte-operacao",
                "/posts/norte-patio",
                "/skills/cnh-d",
                "/shifts/manha",
                "/employees/norte-operacao-01"
            })
    @DisplayName("não exclui o que está em uso")
    void emUso(String caminho) {
        Resposta resposta = delete(entrar(ADMIN), caminho);
        assertThat(resposta.status()).isEqualTo(409);
        assertThat(resposta.codigo()).isEqualTo("in_use");
    }

    @Test
    @DisplayName("quem tem turnos pela frente não muda de setor")
    void mudarDeSetor() {
        Map<String, Object> outro = funcionario();
        outro.put("sectorId", "norte-manutencao");
        outro.put("defaultPostId", "norte-lavagem");
        assertThat(put(entrar(ADMIN), "/employees/norte-operacao-10", outro).codigo())
                .isEqualTo("in_use");
    }

    @Test
    @DisplayName("unidade nova nasce com as regras de exemplo, que podem ser trocadas")
    void regras() {
        String admin = entrar(ADMIN);
        String id = post(
                        admin,
                        "/units",
                        Map.of(
                                "name", "Garagem Leste",
                                "kind", "garage",
                                "city", "Ipê-Mirim",
                                "nightStart", "22:00",
                                "nightEnd", "05:00"))
                .corpo()
                .path("id")
                .asString();
        assertThat(get(admin, "/catalog")
                        .corpo()
                        .path("rules")
                        .valueStream()
                        .filter(r -> r.path("unitId").asString().equals(id)))
                .hasSize(6);

        Map<String, Object> descanso = Map.of("rule", "minRest", "enabled", true, "severity", "warn", "value", 10.5);
        Resposta gravadas = put(admin, "/units/" + id + "/rules", List.of(descanso));
        assertThat(gravadas.corpo().at("/0/value").asDouble()).isEqualTo(10.5);
        assertThat(gravadas.corpo().at("/0/unitId").asString()).isEqualTo(id);

        Map<String, Object> sobreposicao = Map.of("rule", "overlap", "enabled", false, "severity", "warn");
        assertThat(put(admin, "/units/" + id + "/rules", List.of(sobreposicao)).status())
                .isEqualTo(422);
        Map<String, Object> semValor = Map.of("rule", "minRest", "enabled", true, "severity", "warn");
        assertThat(put(admin, "/units/" + id + "/rules", List.of(semValor)).status())
                .isEqualTo(422);
    }
}
