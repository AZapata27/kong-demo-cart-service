package io.quind.demo.cart.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.SpringBootVersion;
import org.springframework.stereotype.Component;

/** Identifies this implementation: name, version and runtime (e.g. spring-boot/3.5.16). */
@Component
public class ServiceInfo {

    private final String name;
    private final String version;
    private final String runtime;

    public ServiceInfo(@Value("${spring.application.name}") String name,
                       @Value("${service.version}") String version,
                       @Value("${service.runtime}") String runtime) {
        this.name = name;
        this.version = version;
        this.runtime = runtime + "/" + SpringBootVersion.getVersion();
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
