package io.github.betobelch.turno.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;

final class AuthDtos {

    private AuthDtos() {}

    // O BCrypt só lê os primeiros 72 bytes: aceitar mais daria uma falsa impressão de segurança.
    @Schema(name = "Credentials")
    record Credenciais(
            @NotBlank @Size(max = 254) String email,
            @NotBlank @Size(max = 72) String password) {}

    @Schema(name = "RefreshRequest")
    record PedidoRenovacao(@NotBlank @Size(max = 200) String refreshToken) {}

    @Schema(name = "SessionUser")
    record UsuarioDto(String id, String name, Perfil role, String sectorId, List<String> sectorIds, String employeeId) {

        static UsuarioDto de(Sessao sessao) {
            List<String> setores = sessao.setores();
            return new UsuarioDto(
                    sessao.usuarioId(),
                    sessao.nome(),
                    sessao.perfil(),
                    setores.isEmpty() ? null : setores.getFirst(),
                    setores,
                    sessao.funcionarioId());
        }
    }

    /** @param expiresIn segundos até o token de acesso vencer */
    @Schema(name = "Session")
    record SessaoDto(String token, String refreshToken, long expiresIn, UsuarioDto user) {}
}
