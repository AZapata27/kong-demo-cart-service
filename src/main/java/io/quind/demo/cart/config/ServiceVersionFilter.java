package io.quind.demo.cart.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Adds {@code X-Service-Version} and {@code X-Service-Runtime} to every response, so a
 * canary split in the gateway is visible from the client side.
 */
@Component
public class ServiceVersionFilter extends OncePerRequestFilter {

    public static final String VERSION_HEADER = "X-Service-Version";
    public static final String RUNTIME_HEADER = "X-Service-Runtime";

    private final ServiceInfo info;

    public ServiceVersionFilter(ServiceInfo info) {
        this.info = info;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        response.setHeader(VERSION_HEADER, info.version());
        response.setHeader(RUNTIME_HEADER, info.runtime());
        chain.doFilter(request, response);
    }
}
