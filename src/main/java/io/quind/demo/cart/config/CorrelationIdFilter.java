package io.quind.demo.cart.config;

import io.opentelemetry.api.trace.Span;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Links each request to the correlation id that Kong's correlation-id plugin sends in
 * {@code X-Request-ID}:
 * <ul>
 *   <li>MDC key {@code correlation_id}: every log line of the request carries it (console
 *       pattern and OTLP logs sent by the OpenTelemetry agent).</li>
 *   <li>Span attribute {@code correlation_id} on the server span the agent created, so Tempo
 *       can search by it. Without the agent the OpenTelemetry API is a no-op.</li>
 * </ul>
 * It also writes one access log line per request (except health checks), so Loki has a log to
 * jump to the trace from.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter extends OncePerRequestFilter {

    public static final String HEADER = "X-Request-ID";
    public static final String KEY = "correlation_id";
    private static final int MAX_LENGTH = 128;

    private static final Logger log = LoggerFactory.getLogger(CorrelationIdFilter.class);

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String correlationId = sanitize(request.getHeader(HEADER));
        long start = System.nanoTime();
        if (correlationId != null) {
            MDC.put(KEY, correlationId);
            Span.current().setAttribute(KEY, correlationId);
        }
        try {
            chain.doFilter(request, response);
        } finally {
            long millis = (System.nanoTime() - start) / 1_000_000;
            // Kong's active health checks hit /health/readiness every 5 s: not worth a log line.
            if (!request.getRequestURI().startsWith("/health")) {
                log.info("{} {} -> {} in {} ms", request.getMethod(), request.getRequestURI(), response.getStatus(), millis);
            }
            MDC.remove(KEY);
        }
    }

    /** The header comes from outside: cap its length and drop control characters (log injection). */
    static String sanitize(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String clean = value.replaceAll("[\\p{Cntrl}]", "");
        return clean.length() > MAX_LENGTH ? clean.substring(0, MAX_LENGTH) : clean;
    }
}
