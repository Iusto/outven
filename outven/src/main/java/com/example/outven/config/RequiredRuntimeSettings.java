package com.example.outven.config;

import java.util.List;

import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;

@Component
class RequiredRuntimeSettings {
    RequiredRuntimeSettings(Environment environment) {
        for (String name : List.of("spring.datasource.url", "spring.datasource.username", "spring.datasource.password",
                "spring.mail.host")) {
            requireText(environment, name);
        }
        if (environment.getProperty("spring.mail.properties.mail.smtp.auth", Boolean.class, true)) {
            requireText(environment, "spring.mail.username");
            requireText(environment, "spring.mail.password");
        }
    }

    private static void requireText(Environment environment, String name) {
        Assert.hasText(environment.getRequiredProperty(name), () -> "Missing runtime setting " + name);
    }
}
