package io.github.betobelch.turno.integracao;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

class TrocasIT extends IntegracaoTest {

    private static final String LIVIA = "livia.prado@turno.example";
    private static final String DAVI = "davi.quintela@turno.example";
    private static final String BRUNA = "bruna.vidigal@turno.example";
    private static final String ITALO = "italo.ramos@turno.example";

    private static String turnoDe(int pessoa, LocalDate dia) {
        return "a-norte-operacao-%02d-%s".formatted(pessoa, dia);
    }

    private Resposta pedir(String email, String tipo, String meu, String doColega) {
        Map<String, Object> corpo = new HashMap<>(Map.of("type", tipo, "assignmentId", meu));
        corpo.put("colleagueAssignmentId", doColega);
        return post(entrar(email), "/swaps", corpo);
    }

    private Resposta agir(String email, String id, String acao) {
        return post(entrar(email), "/swaps/" + id + "/" + acao, Map.of());
    }

    private String dono(String turno) {
        return banco.queryForObject("select funcionario_id from atribuicao where id = ?", String.class, turno);
    }

    private JsonNode pedidoDe(String solicitante, String estado) {
        return get(entrar(ADMIN), "/swaps")
                .corpo()
                .valueStream()
                .filter(t -> t.path("requesterId").asString().equals(solicitante)
                        && t.path("status").asString().equals(estado))
                .findFirst()
                .orElseThrow();
    }

    @Test
    @DisplayName("pedida, aceita e aprovada: os turnos mudam de dono e a versão da escala sobe")
    void fluxoCompleto() {
        // Lívia folga domingo e segunda; Davi, terça e quarta.
        String daLivia = turnoDe(2, PUBLICADA.plusDays(1));
        String doDavi = turnoDe(3, PUBLICADA);
        Map<String, Object> antes = vista(entrar(ADMIN), "norte-operacao", PUBLICADA);

        Resposta pedido = pedir(LIVIA, "swap", daLivia, doDavi);
        assertThat(pedido.status()).isEqualTo(200);
        String id = pedido.corpo().path("id").asString();
        assertThat(agir(DAVI, id, "accept").corpo().path("status").asString()).isEqualTo("accepted");
        assertThat(agir(GESTORA, id, "approve").corpo().path("status").asString())
                .isEqualTo("approved");

        assertThat(dono(daLivia)).isEqualTo("norte-operacao-03");
        assertThat(dono(doDavi)).isEqualTo("norte-operacao-02");
        assertThat(vista(entrar(ADMIN), "norte-operacao", PUBLICADA).get("version"))
                .isNotEqualTo(antes.get("version"));
        JsonNode historico = get(entrar(GESTORA), "/audit?group=swap").corpo().at("/items/0");
        assertThat(historico.path("subject").asString()).isEqualTo("Lívia Prado ↔ Davi Quintela");
        assertThat(historico.at("/before/status").asString()).isEqualTo("accepted");
        assertThat(historico.at("/after/status").asString()).isEqualTo("approved");
    }

    @Test
    @DisplayName("aprovação que fere uma regra é desfeita inteira")
    void aprovacaoBarrada() {
        JsonNode pedido = pedidoDe("norte-operacao-05", "accepted");
        String turno = pedido.at("/assignment/id").asString();
        Resposta resposta = agir(GESTORA, pedido.path("id").asString(), "approve");

        assertThat(resposta.status()).isEqualTo(422);
        assertThat(resposta.codigo()).isEqualTo("has_blocks");
        assertThat(resposta.corpo().at("/violations/0/rule").asString()).isEqualTo("minRest");
        assertThat(dono(turno)).isEqualTo("norte-operacao-05");
        assertThat(pedidoDe("norte-operacao-05", "accepted").path("id")).isEqualTo(pedido.path("id"));
    }

    @Test
    @DisplayName("transição que não existe devolve 409")
    void transicoesInvalidas() {
        String oferta = pedir(CAIO, "offer", turnoDe(1, PUBLICADA), null)
                .corpo()
                .path("id")
                .asString();
        Resposta cedo = agir(GESTORA, oferta, "approve");
        assertThat(cedo.status()).isEqualTo(409);
        assertThat(cedo.codigo()).isEqualTo("swap_transition");

        assertThat(agir(CAIO, oferta, "cancel").status()).isEqualTo(200);
        for (String acao : List.of("cancel", "accept")) {
            assertThat(agir(acao.equals("cancel") ? CAIO : LIVIA, oferta, acao).status())
                    .isEqualTo(409);
        }
        assertThat(agir(GESTORA, oferta, "reject").status()).isEqualTo(409);
        assertThat(agir(GESTORA, oferta, "explodir").status()).isEqualTo(404);
        assertThat(agir(GESTORA, "nenhuma", "approve").status()).isEqualTo(404);
    }

    @Test
    @DisplayName("uma oferta fica com quem aceitar primeiro")
    void ofertaDisputada() {
        String id = pedidoDe("norte-operacao-08", "pending").path("id").asString();
        assertThat(get(entrar(ITALO), "/swaps").corpo().valueStream())
                .anyMatch(t -> t.path("id").asString().equals(id));
        assertThat(agir(ITALO, id, "accept").corpo().path("colleagueId").asString())
                .isEqualTo("norte-operacao-09");
        assertThat(agir(DAVI, id, "accept").codigo()).isEqualTo("swap_transition");
        assertThat(get(entrar(DAVI), "/swaps").corpo().valueStream())
                .noneMatch(t -> t.path("id").asString().equals(id));
    }

    @Test
    @DisplayName("gestor não decide troca de setor que não é dele, e cada um só faz a sua parte")
    void quemPode() {
        String aceita = pedidoDe("norte-operacao-02", "accepted").path("id").asString();
        assertThat(agir(GESTORA_SUL, aceita, "approve").status()).isEqualTo(403);
        assertThat(agir("renan.pacheco@turno.example", aceita, "cancel").status())
                .isEqualTo(403);
        assertThat(agir(LIVIA, aceita, "approve").status()).isEqualTo(403);
        assertThat(agir(GESTORA, aceita, "cancel").status()).isEqualTo(403);
        assertThat(dono(turnoDe(2, PUBLICADA.plusDays(2)))).isEqualTo("norte-operacao-02");

        String oferta = pedidoDe("norte-operacao-08", "pending").path("id").asString();
        assertThat(agir(BRUNA, oferta, "accept").status()).isEqualTo(403);
        assertThat(post(entrar(GESTORA), "/swaps", Map.of("type", "offer", "assignmentId", "x"))
                        .status())
                .isEqualTo(403);
    }

    @Test
    @DisplayName("se o gestor muda o turno depois do pedido, a troca não vale mais")
    void desatualizada() {
        String gestora = entrar(GESTORA);
        String aceita = pedidoDe("norte-operacao-02", "accepted").path("id").asString();
        String turno = turnoDe(2, PUBLICADA.plusDays(2));
        Object mudanca = mudanca(List.of(), List.of(turno), vista(gestora, "norte-operacao", PUBLICADA));
        assertThat(post(gestora, "/schedule/changes", mudanca).status()).isEqualTo(200);
        assertThat(agir(GESTORA, aceita, "approve").codigo()).isEqualTo("swap_stale");
        assertThat(agir(GESTORA, aceita, "reject").status()).isEqualTo(200);
    }

    @Test
    @DisplayName("não aceita turno de outra pessoa, de hoje, em rascunho ou já em troca")
    void pedidosInvalidos() {
        assertThat(pedir(CAIO, "offer", turnoDe(2, PUBLICADA.plusDays(1)), null).status())
                .isEqualTo(422);
        assertThat(pedir(CAIO, "swap", turnoDe(1, PUBLICADA), null).status()).isEqualTo(422);
        assertThat(pedir(CAIO, "offer", turnoDe(1, LocalDate.parse("2026-12-29")), null)
                        .codigo())
                .isEqualTo("swap_past");
        assertThat(pedir(CAIO, "offer", turnoDe(1, RASCUNHO), null).codigo()).isEqualTo("week_not_published");
        assertThat(pedir(CAIO, "offer", turnoDe(1, PUBLICADA.plusDays(4)), null).codigo())
                .isEqualTo("swap_open");
        assertThat(pedir(CAIO, "swap", turnoDe(1, PUBLICADA), "a-sul-operacao-01-2027-01-04")
                        .status())
                .isEqualTo(403);
    }
}
