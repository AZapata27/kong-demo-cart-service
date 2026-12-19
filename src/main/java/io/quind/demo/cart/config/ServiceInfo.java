package io.quind.demo.cart.config;

import jakarta.inject.Singleton;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/** Identifies this implementation: name, version and runtime (e.g. quarkus/3.33.5.1). */
@Singleton
public class ServiceInfo {

    private final String name;
    private final String version;
    private final String runtime;

    public ServiceInfo(@ConfigProperty(name = "quarkus.application.name") String name,
                       @ConfigProperty(name = "service.version") String version,
                       @ConfigProperty(name = "service.runtime") String runtime) {
        this.name = name;
        this.version = version;
        this.runtime = runtime;
    }

    public String name() {
        return name;
    }

    public String version() {
        return version;
    }

    public String runtime() {
        return runtime;
    }
}
