package io.github.betobelch.turno.auth;

import io.github.betobelch.turno.auth.AuthDtos.Credenciais;
import io.github.betobelch.turno.auth.AuthDtos.PedidoRenovacao;
import io.github.betobelch.turno.auth.AuthDtos.SessaoDto;
import io.github.betobelch.turno.auth.AuthDtos.UsuarioDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Sessão")
@RestController
@RequestMapping("/auth")
class AuthController {

    private final AuthService servico;

    AuthController(AuthService servico) {
        this.servico = servico;
    }

    @Operation(summary = "Entra com e-mail e senha")
    @SecurityRequirements
    @PostMapping("/login")
    SessaoDto entrar(@Valid @RequestBody Credenciais credenciais) {
        return servico.entrar(credenciais);
    }

    @Operation(summary = "Troca o token de renovação por um novo par de tokens")
    @SecurityRequirements
    @PostMapping("/refresh")
    SessaoDto renovar(@Valid @RequestBody PedidoRenovacao pedido) {
        return servico.renovar(pedido.refreshToken());
    }

    @Operation(summary = "Encerra a sessão e invalida o token de renovação")
    @SecurityRequirements
    @PostMapping("/logout")
    void sair(@Valid @RequestBody PedidoRenovacao pedido) {
        servico.sair(pedido.refreshToken());
    }

    @Operation(summary = "Quem está na sessão")
    @GetMapping("/me")
    UsuarioDto quemSou() {
        return UsuarioDto.de(Sessao.atual());
    }
}
