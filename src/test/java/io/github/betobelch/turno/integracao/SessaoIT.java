package io.github.betobelch.turno.integracao;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class SessaoIT extends IntegracaoTest {

    private Resposta renovar(String token) {
        return post(null, "/auth/refresh", Map.of("refreshToken", token));
    }

    private static String renovacao(Resposta sessao) {
        return sessao.corpo().path("refreshToken").asString();
    }

    @Test
    @DisplayName("entra com e-mail e senha e recebe os dois tokens")
    void entra() {
        Resposta sessao = login(" Gestora.Norte@turno.example ");

        assertThat(sessao.status()).isEqualTo(200);
        assertThat(sessao.corpo().path("expiresIn").asInt()).isEqualTo(900);
        assertThat(sessao.corpo().at("/user/role").asString()).isEqualTo("manager");
        assertThat(sessao.corpo().at("/user/sectorId").asString()).isEqualTo("norte-operacao");
        Resposta eu = get(sessao.corpo().path("token").asString(), "/auth/me");
        assertThat(eu.corpo()).isEqualTo(sessao.corpo().path("user"));
    }

    @ParameterizedTest
    @ValueSource(strings = {ADMIN, "ninguem@turno.example"})
    @DisplayName("senha errada e e-mail desconhecido recebem a mesma resposta")
    void credenciaisInvalidas(String email) {
        Resposta resposta = post(null, "/auth/login", Map.of("email", email, "password", "errada"));
        assertThat(resposta.status()).isEqualTo(401);
        assertThat(resposta.codigo()).isEqualTo("bad_credentials");
        assertThat(resposta.corpo().path("detail").asString()).isEqualTo("E-mail ou senha incorretos.");
    }

    @Test
    @DisplayName("renovar troca os tokens, e o antigo reutilizado derruba a sessão")
    void renovacaoDeUsoUnico() {
        String primeiro = renovacao(login(ADMIN));
        Resposta renovada = renovar(primeiro);
        assertThat(renovada.status()).isEqualTo(200);
        String segundo = renovacao(renovada);
        assertThat(segundo).isNotEqualTo(primeiro);

        assertThat(renovar(primeiro).status()).isEqualTo(401);
        assertThat(renovar(segundo).status()).isEqualTo(401);
    }

    @Test
    @DisplayName("sair invalida o token de renovação")
    void sair() {
        String token = renovacao(login(ADMIN));
        assertThat(post(null, "/auth/logout", Map.of("refreshToken", token)).status())
                .isEqualTo(200);
        assertThat(renovar(token).codigo()).isEqualTo("unauthorized");
    }

    @Test
    @DisplayName("o banco guarda resumos, nunca a senha nem o token")
    void nadaEmTextoPuro() {
        String token = renovacao(login(ADMIN));
        assertThat(banco.queryForList("select resumo from token_renovacao", String.class))
                .doesNotContain(token)
                .allMatch(r -> r.length() == 64);
        assertThat(banco.queryForList("select senha_hash from usuario", String.class))
                .allMatch(h -> h.startsWith("$2a$10$"));
    }

    @Test
    @DisplayName("sem token, com token adulterado ou sem assinatura, a resposta é 401 em ProblemDetail")
    void tokenInvalido() {
        String token = entrar(CAIO);
        String[] partes = token.split("\\.");
        String semAssinatura = "eyJhbGciOiJub25lIn0." + partes[1] + ".";
        for (String ruim : List.of("lixo", partes[0] + "." + partes[1] + ".AAAA", semAssinatura)) {
            assertThat(get(ruim, "/catalog").status()).isEqualTo(401);
        }
        Resposta anonima = get(null, "/catalog");
        assertThat(anonima.status()).isEqualTo(401);
        assertThat(anonima.codigo()).isEqualTo("unauthorized");
        assertThat(anonima.http().getContentType()).startsWith("application/problem+json");
        assertThat(anonima.http().getHeader("X-Correlation-Id")).isNotBlank();
    }
}
