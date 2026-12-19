package io.quind.demo.cart.api;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.Map;

/**
 * RFC 9457 problem details, with the same fields v1 (Spring {@code ProblemDetail}) returns.
 * {@code code} and {@code errors} are extension members.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Problem(String type, String title, int status, String detail, String instance,
                      String code, Map<String, String> errors) {

    public static final String MEDIA_TYPE = "application/problem+json";

    public static Response response(int status, String detail, String instance, String code,
                                    Map<String, String> errors) {
        Problem body = new Problem("about:blank", reason(status), status, detail, instance, code, errors);
        return Response.status(status).type(MediaType.valueOf(MEDIA_TYPE)).entity(body).build();
    }

    /** Same reason phrases as Spring's {@code HttpStatus}. */
    private static String reason(int status) {
        if (status == 422) {
            return "Unprocessable Entity";
        }
        Response.Status known = Response.Status.fromStatusCode(status);
        return known != null ? known.getReasonPhrase() : "HTTP " + status;
    }
}
