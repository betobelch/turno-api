package io.github.betobelch.turno.integracao;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class EscalaIT extends IntegracaoTest {

    private static final String SETOR = "norte-operacao";
    private static final String PESSOA = "norte-operacao-01";

    private Resposta gravar(String token, Object corpo) {
        return post(token, "/schedule/changes", corpo);
    }

    @Test
    @DisplayName("cria, move e remove um turno, com o histórico de cada passo")
    void ciclo() {
        String gestora = entrar(GESTORA);
        Map<String, Object> novo = turno("t-1", PESSOA, VAZIA, "manha", "norte-patio");
        Resposta criado = gravar(gestora, mudanca(List.of(novo), List.of(), vista(gestora, SETOR, VAZIA)));
        assertThat(criado.status()).isEqualTo(200);
        assertThat(criado.corpo().at("/weeks/0/version").asLong()).isZero();

        Map<String, Object> movido = turno("t-1", PESSOA, VAZIA.plusDays(2), "tarde", "norte-patio");
        Resposta depois = gravar(gestora, mudanca(List.of(movido), List.of(), vista(gestora, SETOR, VAZIA)));
        assertThat(depois.corpo().at("/weeks/0/version").asLong()).isOne();

        assertThat(gravar(gestora, mudanca(List.of(), List.of("t-1"), vista(gestora, SETOR, VAZIA)))
                        .status())
                .isEqualTo(200);
        assertThat(turnosNoBanco("t-1")).isZero();

        JsonNode historico = get(gestora, "/audit?group=shift").corpo().path("items");
        assertThat(historico.valueStream().limit(3))
                .extracting(h -> h.path("action").asString())
                .containsExactly("shift.removed", "shift.changed", "shift.assigned");
        assertThat(historico.at("/1/detail").asString()).isEqualTo("2027-01-18 · M · Pátio → T · Pátio");
        assertThat(historico.at("/1/before/shiftId").asString()).isEqualTo("manha");
        assertThat(historico.at("/1/after/shiftId").asString()).isEqualTo("tarde");
    }

    @Test
    @DisplayName("grava em lote, ou nada")
    void lote() {
        String gestora = entrar(GESTORA);
        List<Map<String, Object>> lote = List.of(
                turno("t-1", PESSOA, VAZIA, "manha", "norte-patio"),
                turno("t-2", "norte-operacao-02", VAZIA, "manha", "norte-patio"),
                turno("t-3", "nao-existe", VAZIA, "manha", "norte-patio"));
        Resposta recusada = gravar(gestora, mudanca(lote, List.of(), vista(gestora, SETOR, VAZIA)));
        assertThat(recusada.corpo().at("/errors/0/field").asString()).isEqualTo("upserts[2].employeeId");
        assertThat(turnosNoBanco("t-1")).isZero();

        assertThat(gravar(gestora, mudanca(lote.subList(0, 2), List.of(), vista(gestora, SETOR, VAZIA)))
                        .status())
                .isEqualTo(200);
        assertThat(turnosNoBanco("t-1") + turnosNoBanco("t-2")).isEqualTo(2);
    }

    @Test
    @DisplayName("quem grava por cima de uma versão antiga recebe 409 com a explicação")
    void versaoAntiga() {
        String gestora = entrar(GESTORA);
        String admin = entrar(ADMIN);
        Map<String, Object> vistaPelasDuas = vista(gestora, SETOR, RASCUNHO);

        String primeiro = "a-norte-operacao-02-2027-01-12";
        String segundo = "a-norte-operacao-03-2027-01-11";
        assertThat(gravar(admin, mudanca(List.of(), List.of(primeiro), vistaPelasDuas))
                        .status())
                .isEqualTo(200);
        Resposta conflito = gravar(gestora, mudanca(List.of(), List.of(segundo), vistaPelasDuas));

        assertThat(conflito.status()).isEqualTo(409);
        assertThat(conflito.codigo()).isEqualTo("version_conflict");
        assertThat(conflito.corpo().path("detail").asString())
                .isEqualTo("Otávio Lemos alterou a semana de 11/01 em 29/12 às 10:00, depois que você a abriu. "
                        + "Nada foi gravado: recarregue e refaça.");
        assertThat(conflito.corpo().at("/weeks/0/version").asLong())
                .isGreaterThan(((Number) vistaPelasDuas.get("version")).longValue());
        assertThat(turnosNoBanco(segundo)).isOne();
    }

    @Test
    @DisplayName("quem não diz a versão que viu não grava")
    void semVersao() {
        Resposta resposta = gravar(entrar(GESTORA), mudanca(List.of(), List.of("a-norte-operacao-02-2027-01-12")));
        assertThat(resposta.status()).isEqualTo(422);
        assertThat(resposta.corpo().at("/errors/0/field").asString()).isEqualTo("weeks");
    }

    @Test
    @DisplayName("de duas gravações no mesmo instante, só uma vale")
    void simultaneas() throws Exception {
        String gestora = entrar(GESTORA);
        String admin = entrar(ADMIN);
        // Em uma semana existente e em uma que ainda não tem registro.
        for (var semana : List.of(RASCUNHO, VAZIA)) {
            Map<String, Object> vista = vista(gestora, SETOR, semana);
            CyclicBarrier largada = new CyclicBarrier(2);
            Callable<Integer> da = () -> {
                largada.await(5, TimeUnit.SECONDS);
                return gravar(
                                gestora,
                                mudanca(
                                        List.of(turno(
                                                "g" + semana, "norte-operacao-02", semana, "manha", "norte-patio")),
                                        List.of(),
                                        vista))
                        .status();
            };
            Callable<Integer> doAdmin = () -> {
                largada.await(5, TimeUnit.SECONDS);
                return gravar(
                                admin,
                                mudanca(
                                        List.of(turno(
                                                "a" + semana, "norte-operacao-05", semana, "tarde", "norte-patio")),
                                        List.of(),
                                        vista))
                        .status();
            };
            try (ExecutorService duas = Executors.newFixedThreadPool(2)) {
                List<Integer> respostas = new ArrayList<>();
                for (Future<Integer> f : duas.invokeAll(List.of(da, doAdmin))) {
                    respostas.add(f.get());
                }
                assertThat(respostas).containsExactlyInAnyOrder(200, 409);
            }
            assertThat(turnosNoBanco("g" + semana) + turnosNoBanco("a" + semana))
                    .isOne();
        }
    }

    @Test
    @DisplayName("repetir uma gravação que já chegou não duplica nem dá conflito")
    void repetir() {
        String gestora = entrar(GESTORA);
        Object corpo = mudanca(
                List.of(turno("t-1", PESSOA, VAZIA, "manha", "norte-patio")), List.of(), vista(gestora, SETOR, VAZIA));
        assertThat(gravar(gestora, corpo).status()).isEqualTo(200);
        assertThat(gravar(gestora, corpo).status()).isEqualTo(200);
        assertThat(turnosNoBanco("t-1")).isOne();
        assertThat(get(gestora, "/audit?group=shift").corpo().path("total").asInt())
                .isOne();
    }

    @Test
    @DisplayName("no rascunho o bloqueio vira pendência; na publicada, impede a gravação")
    void regrasPorEstado() {
        String gestora = entrar(GESTORA);
        // Caio trabalha de manhã na terça: a tarde de segunda deixa só 8 horas de descanso.
        Map<String, Object> tarde =
                turno("a-%s-%s".formatted(PESSOA, RASCUNHO), PESSOA, RASCUNHO, "tarde", "norte-patio");
        Resposta rascunho = gravar(gestora, mudanca(List.of(tarde), List.of(), vista(gestora, SETOR, RASCUNHO)));
        assertThat(rascunho.status()).isEqualTo(200);
        assertThat(rascunho.corpo().at("/violations/0/rule").asString()).isEqualTo("minRest");

        String id = "a-%s-%s".formatted(PESSOA, PUBLICADA);
        Map<String, Object> publicada = turno(id, PESSOA, PUBLICADA, "tarde", "norte-patio");
        Resposta recusada = gravar(gestora, mudanca(List.of(publicada), List.of(), vista(gestora, SETOR, PUBLICADA)));
        assertThat(recusada.status()).isEqualTo(422);
        assertThat(recusada.codigo()).isEqualTo("has_blocks");
        JsonNode violacao = recusada.corpo().at("/violations/0");
        assertThat(violacao.path("severity").asString()).isEqualTo("block");
        assertThat(violacao.path("employeeId").asString()).isEqualTo(PESSOA);
        assertThat(violacao.path("date").asString()).isEqualTo("2027-01-05");
        assertThat(violacao.path("otherDate").asString()).isEqualTo("2027-01-04");
        assertThat(violacao.path("message").asString())
                .isEqualTo("Descanso de 8h entre o turno de 04/01 e o de 05/01. O mínimo é 11h.");
        assertThat(banco.queryForObject("select modelo_turno_id from atribuicao where id = ?", String.class, id))
                .isEqualTo("manha");
    }

    @Test
    @DisplayName("semana fechada não muda")
    void fechada() {
        String gestora = entrar(GESTORA);
        String id = "a-%s-%s".formatted(PESSOA, FECHADA);
        Resposta resposta = gravar(gestora, mudanca(List.of(), List.of(id), vista(gestora, SETOR, FECHADA)));
        assertThat(resposta.codigo()).isEqualTo("week_closed");
        assertThat(turnosNoBanco(id)).isOne();
    }

    @Test
    @DisplayName("valida sem gravar")
    void validar() {
        String gestora = entrar(GESTORA);
        Map<String, Object> tarde =
                turno("a-%s-%s".formatted(PESSOA, RASCUNHO), PESSOA, RASCUNHO, "tarde", "norte-patio");
        Resposta resposta =
                post(gestora, "/schedule/validate", Map.of("upserts", List.of(tarde), "removals", List.of()));
        assertThat(resposta.corpo().path("allowed").asBoolean()).isFalse();
        assertThat(resposta.corpo().at("/violations/0/actual").asInt()).isEqualTo(480);
        assertThat(get(gestora, "/audit?group=shift").corpo().path("total").asInt())
                .isZero();
    }

    @Test
    @DisplayName("as pendências do rascunho são as mesmas do quadro do front-end")
    void pendencias() {
        String gestora = entrar(GESTORA);
        JsonNode pendencias = get(gestora, "/schedule/issues?sectorId=%s&weekStart=%s".formatted(SETOR, RASCUNHO))
                .corpo();
        // O mesmo número que board.store.spec.ts espera do motor em TypeScript.
        assertThat(pendencias
                        .valueStream()
                        .filter(v -> v.path("severity").asString().equals("block")))
                .hasSize(5);
        assertThat(get(gestora, "/schedule/issues?sectorId=norte-operacao&weekStart=2027-01-12")
                        .status())
                .isEqualTo(422);
    }

    @Test
    @DisplayName("a cobertura mostra a noite de sexta sem o fiscal")
    void cobertura() {
        JsonNode semana = get(entrar(GESTORA), "/schedule/coverage?sectorId=%s&weekStart=%s".formatted(SETOR, RASCUNHO))
                .corpo();
        assertThat(semana.size()).isEqualTo(7);
        JsonNode noite = semana.get(4)
                .path("shifts")
                .valueStream()
                .filter(t -> t.path("shiftId").asString().equals("noite"))
                .findFirst()
                .orElseThrow();
        assertThat(noite.path("needed").asInt()).isOne();
        assertThat(noite.path("missing").asInt()).isOne();
    }

    @Test
    @DisplayName("publica só sem bloqueios, fecha, e não volta atrás")
    void publicarEFechar() {
        String gestora = entrar(GESTORA);
        Resposta barrada =
                post(gestora, "/schedule/publish", Map.of("weeks", List.of(vista(gestora, SETOR, RASCUNHO))));
        assertThat(barrada.codigo()).isEqualTo("has_blocks");
        assertThat(barrada.corpo().path("violations").size()).isEqualTo(5);

        gravar(
                gestora,
                mudanca(
                        List.of(turno("t-1", PESSOA, VAZIA, "manha", "norte-patio")),
                        List.of(),
                        vista(gestora, SETOR, VAZIA)));
        Map<String, Object> antes = vista(gestora, SETOR, VAZIA);
        Resposta publicada = post(gestora, "/schedule/publish", Map.of("weeks", List.of(antes)));
        assertThat(publicada.corpo().at("/weeks/0/status").asString()).isEqualTo("published");
        assertThat(publicada.corpo().at("/weeks/0/version").asLong())
                .isEqualTo(vista(gestora, SETOR, VAZIA).get("version"));
        assertThat(post(gestora, "/schedule/publish", Map.of("weeks", List.of(antes)))
                        .codigo())
                .isEqualTo("week_not_draft");

        assertThat(post(gestora, "/schedule/close", Map.of("weeks", List.of(antes)))
                        .codigo())
                .isEqualTo("version_conflict");
        Map<String, Object> agora = vista(gestora, SETOR, VAZIA);
        assertThat(post(gestora, "/schedule/close", Map.of("weeks", List.of(agora)))
                        .status())
                .isEqualTo(200);
        assertThat(post(gestora, "/schedule/close", Map.of("weeks", List.of(agora)))
                        .codigo())
                .isEqualTo("week_not_published");
        assertThat(get(gestora, "/audit?group=week")
                        .corpo()
                        .at("/items/0/after/status")
                        .asString())
                .isEqualTo("closed");
    }

    @Test
    @DisplayName("período ao contrário ou longo demais é recusado")
    void periodo() {
        String gestora = entrar(GESTORA);
        for (String periodo : List.of("from=2027-01-10&to=2027-01-01", "from=2020-01-01&to=2027-01-01")) {
            assertThat(get(gestora, "/schedule?" + periodo).status()).isEqualTo(422);
        }
        assertThat(get(gestora, "/schedule?from=ontem&to=2027-01-01").status()).isEqualTo(400);
        assertThat(get(gestora, "/nada").status()).isEqualTo(404);
        assertThat(new HashMap<>(vista(gestora, SETOR, VAZIA)).get("version")).isNull();
    }
}
