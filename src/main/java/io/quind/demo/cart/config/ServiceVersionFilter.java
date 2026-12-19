package io.quind.demo.cart.config;

import jakarta.ws.rs.container.ContainerResponseContext;
import org.jboss.resteasy.reactive.server.ServerResponseFilter;

/**
 * Adds {@code X-Service-Version} and {@code X-Service-Runtime} to every REST response.
 * Was a servlet {@code OncePerRequestFilter}.
 */
public class ServiceVersionFilter {

    public static final String VERSION_HEADER = "X-Service-Version";
    public static final String RUNTIME_HEADER = "X-Service-Runtime";

    private final ServiceInfo info;

    public ServiceVersionFilter(ServiceInfo info) {
        this.info = info;
    }

    @ServerResponseFilter
    public void addHeaders(ContainerResponseContext response) {
        response.getHeaders().putSingle(VERSION_HEADER, info.version());
        response.getHeaders().putSingle(RUNTIME_HEADER, info.runtime());
    }
}
