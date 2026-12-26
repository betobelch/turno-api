package io.github.betobelch.turno.auth;

import io.github.betobelch.turno.auth.AuthDtos.Credenciais;
import io.github.betobelch.turno.auth.AuthDtos.SessaoDto;
import io.github.betobelch.turno.auth.AuthDtos.UsuarioDto;
import io.github.betobelch.turno.comum.Calendario;
import io.github.betobelch.turno.comum.CodigoErro;
import io.github.betobelch.turno.comum.ErroApi;
import io.github.betobelch.turno.comum.Propriedades;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class AuthService {

    private static final Logger LOG = LoggerFactory.getLogger(AuthService.class);
    private static final SecureRandom ALEATORIO = new SecureRandom();

    private final UsuarioRepository usuarios;
    private final TokenRenovacaoRepository tokens;
    private final PasswordEncoder senhas;
    private final JwtEncoder codificador;
    private final Calendario calendario;
    private final Propriedades.Jwt prazos;
    private final String hashDeNinguem;

    AuthService(
            UsuarioRepository usuarios,
            TokenRenovacaoRepository tokens,
            PasswordEncoder senhas,
            JwtEncoder codificador,
            Calendario calendario,
            Propriedades propriedades) {
        this.usuarios = usuarios;
        this.tokens = tokens;
        this.senhas = senhas;
        this.codificador = codificador;
        this.calendario = calendario;
        this.prazos = propriedades.jwt();
        this.hashDeNinguem = senhas.encode(UUID.randomUUID().toString());
    }

    @Transactional
    SessaoDto entrar(Credenciais credenciais) {
        Optional<Usuario> usuario =
                usuarios.findByEmail(credenciais.email().strip().toLowerCase(Locale.ROOT));
        // Confere uma senha mesmo sem usuário: o tempo de resposta não revela quais e-mails existem.
        String hash = usuario.map(Usuario::getSenhaHash).orElse(hashDeNinguem);
        if (!senhas.matches(credenciais.password(), hash) || usuario.isEmpty()) {
            throw new ErroApi(CodigoErro.CREDENCIAIS_INVALIDAS);
        }
        tokens.apagarVencidos(usuario.get().getId(), calendario.agora());
        return abrir(usuario.get(), UUID.randomUUID());
    }

    /**
     * Troca o token de renovação por um novo par. Um token já usado que volta a aparecer foi copiado por alguém: a
     * família inteira cai e a pessoa entra de novo.
     */
    @Transactional(noRollbackFor = ErroApi.class)
    SessaoDto renovar(String recebido) {
        TokenRenovacao token =
                tokens.findByResumo(resumir(recebido)).orElseThrow(() -> new ErroApi(CodigoErro.NAO_AUTENTICADO));
        Instant agora = calendario.agora();
        if (token.foiUsado()) {
            LOG.warn("Token de renovação reutilizado pelo usuário {}: sessão encerrada", token.getUsuarioId());
            tokens.apagarFamilia(token.getFamilia());
            throw new ErroApi(CodigoErro.NAO_AUTENTICADO);
        }
        if (token.expirou(agora)) {
            throw new ErroApi(CodigoErro.NAO_AUTENTICADO);
        }
        token.usar(agora);
        Usuario usuario =
                usuarios.findById(token.getUsuarioId()).orElseThrow(() -> new ErroApi(CodigoErro.NAO_AUTENTICADO));
        return abrir(usuario, token.getFamilia());
    }

    @Transactional
    void sair(String recebido) {
        tokens.findByResumo(resumir(recebido)).ifPresent(t -> tokens.apagarFamilia(t.getFamilia()));
    }

    private SessaoDto abrir(Usuario usuario, UUID familia) {
        Sessao sessao = new Sessao(
                usuario.getId(),
                usuario.getNome(),
                usuario.getPerfil(),
                setoresDe(usuario),
                usuario.getFuncionarioId());
        byte[] bytes = new byte[32];
        ALEATORIO.nextBytes(bytes);
        String renovacao = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant expira = calendario.agora().plus(prazos.renovacao());
        tokens.save(new TokenRenovacao(usuario.getId(), familia, resumir(renovacao), expira));
        return new SessaoDto(tokenDeAcesso(sessao), renovacao, prazos.duracao().toSeconds(), UsuarioDto.de(sessao));
    }

    private List<String> setoresDe(Usuario usuario) {
        return switch (usuario.getPerfil()) {
            case ADMIN -> List.of();
            case GESTOR -> usuario.getSetores().stream().sorted().toList();
            case FUNCIONARIO ->
                usuarios.setorDoFuncionario(usuario.getFuncionarioId()).stream().toList();
        };
    }

    private String tokenDeAcesso(Sessao sessao) {
        Instant agora = calendario.agora();
        JwtClaimsSet.Builder dados = JwtClaimsSet.builder()
                .issuer(ConfiguracaoSeguranca.EMISSOR)
                .subject(sessao.usuarioId())
                .issuedAt(agora)
                .expiresAt(agora.plus(prazos.duracao()))
                .claim(Sessao.NOME, sessao.nome())
                .claim(Sessao.PERFIL, sessao.perfil().name())
                .claim(Sessao.SETORES, sessao.setores());
        if (sessao.funcionarioId() != null) {
            dados.claim(Sessao.FUNCIONARIO, sessao.funcionarioId());
        }
        JwsHeader cabecalho = JwsHeader.with(MacAlgorithm.HS256).build();
        return codificador
                .encode(JwtEncoderParameters.from(cabecalho, dados.build()))
                .getTokenValue();
    }

    private static String resumir(String token) {
        try {
            byte[] resumo = MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(resumo);
        } catch (NoSuchAlgorithmException erro) {
            throw new IllegalStateException(erro);
        }
    }
}
