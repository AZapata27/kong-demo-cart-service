package io.quind.demo.cart.api;

import io.quind.demo.cart.domain.BusinessRuleException;
import io.quind.demo.cart.domain.NotFoundException;
import jakarta.persistence.OptimisticLockException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import jakarta.ws.rs.WebApplicationException;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import org.hibernate.StaleObjectStateException;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Maps errors to problem details with a stable {@code code}. Was a Spring
 * {@code @RestControllerAdvice}; here each method is a Quarkus REST {@code @ServerExceptionMapper}.
 */
public class ExceptionMappers {

    @ServerExceptionMapper
    public Response notFound(NotFoundException ex, UriInfo uri) {
        return Problem.response(404, ex.getMessage(), path(uri), ex.code(), null);
    }

    @ServerExceptionMapper
    public Response businessRule(BusinessRuleException ex, UriInfo uri) {
        return Problem.response(422, ex.getMessage(), path(uri), ex.code(), null);
    }

    @ServerExceptionMapper({OptimisticLockException.class, StaleObjectStateException.class})
    public Response conflict(RuntimeException ex, UriInfo uri) {
        return Problem.response(409, "The resource was modified by another request, retry",
                path(uri), "CONCURRENT_MODIFICATION", null);
    }

    @ServerExceptionMapper
    public Response validation(ConstraintViolationException ex, UriInfo uri) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (ConstraintViolation<?> violation : ex.getConstraintViolations()) {
            errors.putIfAbsent(leaf(violation.getPropertyPath()), violation.getMessage());
        }
        return Problem.response(400, "Request validation failed", path(uri),
                "VALIDATION_ERROR", errors);
    }

    /** Malformed JSON, unknown routes, wrong methods: keep the problem+json shape. */
    @ServerExceptionMapper
    public Response http(WebApplicationException ex, UriInfo uri) {
        return Problem.response(ex.getResponse().getStatus(), ex.getMessage(), path(uri), null, null);
    }

    private static String leaf(Path path) {
        String name = "";
        for (Path.Node node : path) {
            name = node.getName();
        }
        return name;
    }

    private static String path(UriInfo uri) {
        return "/" + uri.getPath().replaceFirst("^/", "");
    }
}
