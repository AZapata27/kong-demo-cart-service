package io.quind.demo.cart.api;

import io.quind.demo.cart.config.ServiceInfo;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@Tag(name = "Service")
@Path("/version")
@Produces(MediaType.APPLICATION_JSON)
public class VersionResource {

    public record VersionInfo(String service, String version, String runtime, String javaVersion) {
    }

    private final VersionInfo info;

    public VersionResource(ServiceInfo service) {
        this.info = new VersionInfo(service.name(), service.version(), service.runtime(),
                Runtime.version().toString());
    }

    @Operation(summary = "Which implementation answered (useful to watch a canary split)")
    @GET
    public VersionInfo version() {
        return info;
    }
}
