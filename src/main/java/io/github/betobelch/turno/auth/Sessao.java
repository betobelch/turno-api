package io.github.betobelch.turno.auth;

import io.github.betobelch.turno.comum.CodigoErro;
import io.github.betobelch.turno.comum.ErroApi;
import java.util.List;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

/** Quem fez o pedido, conforme o token de acesso. */
public record Sessao(String usuarioId, String nome, Perfil perfil, List<String> setores, String funcionarioId) {

    static final String NOME = "name";
    static final String PERFIL = "role";
    static final String SETORES = "sectors";
    static final String FUNCIONARIO = "employee";

    public static Sessao atual() {
        Object principal =
                SecurityContextHolder.getContext().getAuthentication().getPrincipal();
        if (!(principal instanceof Jwt jwt)) {
            throw new ErroApi(CodigoErro.NAO_AUTENTICADO);
        }
        return new Sessao(
                jwt.getSubject(),
                jwt.getClaimAsString(NOME),
                Perfil.valueOf(jwt.getClaimAsString(PERFIL)),
                jwt.getClaimAsStringList(SETORES),
                jwt.getClaimAsString(FUNCIONARIO));
    }

    public boolean ehAdmin() {
        return perfil == Perfil.ADMIN;
    }

    public boolean ehFuncionario() {
        return perfil == Perfil.FUNCIONARIO;
    }

    public boolean alcanca(String setorId) {
        return ehAdmin() || setores.contains(setorId);
    }

    public void exigirSetor(String setorId) {
        if (!alcanca(setorId)) {
            throw new ErroApi(CodigoErro.PROIBIDO, "Este setor não está entre os seus.");
        }
    }
}
