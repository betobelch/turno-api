package io.github.betobelch.turno.comum;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Liga todas as linhas de log de um pedido ao mesmo ID, devolvido também na resposta. */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class FiltroCorrelacao extends OncePerRequestFilter {

    public static final String CABECALHO = "X-Correlation-Id";

    private static final Logger LOG = LoggerFactory.getLogger(FiltroCorrelacao.class);
    /** Um ID de fora vai para o log: só passa o que não consegue forjar outra linha. */
    private static final Pattern ACEITO = Pattern.compile("[A-Za-z0-9._-]{1,64}");

    @Override
    protected void doFilterInternal(HttpServletRequest pedido, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        String recebido = pedido.getHeader(CABECALHO);
        String id = recebido != null && ACEITO.matcher(recebido).matches()
                ? recebido
                : UUID.randomUUID().toString();
        long inicio = System.nanoTime();
        resposta.setHeader(CABECALHO, id);
        MDC.put("correlationId", id);
        try {
            cadeia.doFilter(pedido, resposta);
        } finally {
            LOG.atInfo()
                    .addKeyValue("metodo", pedido.getMethod())
                    .addKeyValue("caminho", pedido.getRequestURI())
                    .addKeyValue("status", resposta.getStatus())
                    .addKeyValue("duracaoMs", (System.nanoTime() - inicio) / 1_000_000)
                    .log("pedido atendido");
            MDC.remove("correlationId");
        }
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest pedido) {
        return pedido.getRequestURI().startsWith("/actuator");
    }
}
