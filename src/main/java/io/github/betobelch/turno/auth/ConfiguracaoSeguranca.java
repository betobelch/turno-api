package io.github.betobelch.turno.auth;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import io.github.betobelch.turno.comum.CodigoErro;
import io.github.betobelch.turno.comum.FiltroCorrelacao;
import io.github.betobelch.turno.comum.Propriedades;
import io.github.betobelch.turno.comum.TratadorDeErros;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import tools.jackson.databind.json.JsonMapper;

@Configuration
@EnableMethodSecurity
class ConfiguracaoSeguranca {

    static final String EMISSOR = "turno-api";

    private static final Duration TOLERANCIA = Duration.ofSeconds(5);

    private final Propriedades propriedades;
    private final JsonMapper json;

    ConfiguracaoSeguranca(Propriedades propriedades, JsonMapper json) {
        this.propriedades = propriedades;
        this.json = json;
    }

    /** O token vai no cabeçalho, nunca em cookie, então não há CSRF a tratar. */
    @Bean
    SecurityFilterChain filtros(HttpSecurity http) throws Exception {
        return http.csrf(AbstractHttpConfigurer::disable)
                .cors(c -> c.configurationSource(cors()))
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a.requestMatchers(
                                "/api/auth/login",
                                "/api/auth/refresh",
                                "/api/auth/logout",
                                "/actuator/health/**",
                                "/swagger-ui/**",
                                "/swagger-ui",
                                "/v3/api-docs/**",
                                "/error")
                        .permitAll()
                        .anyRequest()
                        .authenticated())
                .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(perfilComoPapel()))
                        .authenticationEntryPoint(
                                (pedido, resposta, erro) -> escrever(resposta, CodigoErro.NAO_AUTENTICADO))
                        .accessDeniedHandler((pedido, resposta, erro) -> escrever(resposta, CodigoErro.PROIBIDO)))
                .build();
    }

    private void escrever(HttpServletResponse resposta, CodigoErro codigo) throws IOException {
        resposta.setStatus(codigo.status().value());
        resposta.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        resposta.setCharacterEncoding(StandardCharsets.UTF_8.name());
        json.writeValue(resposta.getWriter(), TratadorDeErros.problema(codigo, codigo.mensagem()));
    }

    private static JwtAuthenticationConverter perfilComoPapel() {
        JwtGrantedAuthoritiesConverter papeis = new JwtGrantedAuthoritiesConverter();
        papeis.setAuthoritiesClaimName(Sessao.PERFIL);
        papeis.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter conversor = new JwtAuthenticationConverter();
        conversor.setJwtGrantedAuthoritiesConverter(papeis);
        return conversor;
    }

    private CorsConfigurationSource cors() {
        CorsConfiguration regras = new CorsConfiguration();
        List<String> origens = propriedades.corsOrigens();
        regras.setAllowedOrigins(origens == null ? List.of() : origens);
        regras.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE"));
        regras.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept", FiltroCorrelacao.CABECALHO));
        regras.setExposedHeaders(List.of("X-Total-Count", FiltroCorrelacao.CABECALHO));
        regras.setMaxAge(Duration.ofHours(1));
        UrlBasedCorsConfigurationSource fonte = new UrlBasedCorsConfigurationSource();
        fonte.registerCorsConfiguration("/api/**", regras);
        return fonte;
    }

    private SecretKey chave() {
        return new SecretKeySpec(propriedades.jwt().segredo().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    @Bean
    JwtEncoder codificador() {
        return new NimbusJwtEncoder(new ImmutableSecret<>(chave()));
    }

    @Bean
    JwtDecoder decodificador(Clock relogio) {
        NimbusJwtDecoder decodificador = NimbusJwtDecoder.withSecretKey(chave())
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
        // O mesmo relógio que assina também confere o vencimento.
        JwtTimestampValidator prazo = new JwtTimestampValidator(TOLERANCIA);
        prazo.setClock(relogio);
        decodificador.setJwtValidator(new DelegatingOAuth2TokenValidator<>(prazo, new JwtIssuerValidator(EMISSOR)));
        return decodificador;
    }

    @Bean
    PasswordEncoder senhas() {
        return new BCryptPasswordEncoder();
    }
}
