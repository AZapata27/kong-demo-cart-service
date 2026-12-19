package io.quind.demo.cart.api;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.quind.demo.cart.config.ServiceInfo;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Service")
@RestController
public class VersionController {

    public record VersionInfo(String service, String version, String runtime, String javaVersion) {
    }

    private final VersionInfo info;

    public VersionController(ServiceInfo service) {
        this.info = new VersionInfo(service.name(), service.version(), service.runtime(),
                Runtime.version().toString());
    }

    @Operation(summary = "Which implementation answered (useful to watch a canary split)")
    @GetMapping("/version")
    public VersionInfo version() {
        return info;
    }
}
