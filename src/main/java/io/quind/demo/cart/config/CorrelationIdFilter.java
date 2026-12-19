package io.quind.demo.cart.config;

import io.opentelemetry.api.common.AttributeKey;
import io.opentelemetry.api.trace.Span;
import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ContainerResponseContext;
import org.jboss.logging.Logger;
import org.jboss.logging.MDC;
import org.jboss.resteasy.reactive.server.ServerRequestFilter;
import org.jboss.resteasy.reactive.server.ServerResponseFilter;

import java.util.List;

/**
 * Links each request to the correlation id that Kong's correlation-id plugin sends in
 * {@code X-Request-ID} (same behaviour as v1's servlet filter):
 * <ul>
 *   <li>MDC key {@code correlation_id}: every log line of the request carries it (console
 *       format and the OTLP logs of quarkus-opentelemetry, which copies the MDC).</li>
 *   <li>Span attribute {@code correlation_id} on the server span, so Tempo can search by it,
 *       plus {@code http.request.header.x-request-id} / {@code x-user-id} like v1's Java agent.</li>
 * </ul>
 * It also writes one access log line per request (except health checks).
 */
public class CorrelationIdFilter {

    public static final String HEADER = "X-Request-ID";
    public static final String USER_HEADER = "X-User-Id";
    public static final String KEY = "correlation_id";
    private static final String START = CorrelationIdFilter.class.getName() + ".start";
    private static final int MAX_LENGTH = 128;

    private static final AttributeKey<List<String>> REQUEST_ID_ATTR =
            AttributeKey.stringArrayKey("http.request.header.x-request-id");
    private static final AttributeKey<List<String>> USER_ATTR =
            AttributeKey.stringArrayKey("http.request.header.x-user-id");

    private static final Logger log = Logger.getLogger(CorrelationIdFilter.class);

    @ServerRequestFilter(preMatching = true)
    public void onRequest(ContainerRequestContext request) {
        request.setProperty(START, System.nanoTime());
        Span span = Span.current();
        String correlationId = sanitize(request.getHeaderString(HEADER));
        if (correlationId != null) {
            MDC.put(KEY, correlationId);
            span.setAttribute(KEY, correlationId);
            span.setAttribute(REQUEST_ID_ATTR, List.of(correlationId));
        }
        String user = sanitize(request.getHeaderString(USER_HEADER));
        if (user != null) {
            span.setAttribute(USER_ATTR, List.of(user));
        }
    }

    @ServerResponseFilter
    public void onResponse(ContainerRequestContext request, ContainerResponseContext response) {
        String path = request.getUriInfo().getRequestUri().getRawPath();
        if (!path.startsWith("/health") && request.getProperty(START) instanceof Long start) {
            long millis = (System.nanoTime() - start) / 1_000_000;
            log.infof("%s %s -> %d in %d ms", request.getMethod(), path, response.getStatus(), millis);
        }
        MDC.remove(KEY);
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
