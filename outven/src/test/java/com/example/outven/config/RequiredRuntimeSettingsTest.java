package com.example.outven.config;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

class RequiredRuntimeSettingsTest {
    private MockEnvironment localRelay() {
        return new MockEnvironment()
                .withProperty("spring.datasource.url", "jdbc:h2:mem:settings")
                .withProperty("spring.datasource.username", "test")
                .withProperty("spring.datasource.password", "test")
                .withProperty("spring.mail.host", "127.0.0.1")
                .withProperty("spring.mail.properties.mail.smtp.auth", "false");
    }

    @Test
    void reportsMissingDatabasePasswordByName() {
        var environment = localRelay().withProperty("spring.datasource.password", "  ");
        assertThatThrownBy(() -> new RequiredRuntimeSettings(environment))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("spring.datasource.password");
    }

    @Test
    void authenticatedMailRequiresAPassword() {
        var environment = localRelay().withProperty("spring.mail.properties.mail.smtp.auth", "true")
                .withProperty("spring.mail.username", "test@example.invalid");
        assertThatThrownBy(() -> new RequiredRuntimeSettings(environment))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("spring.mail.password");
    }

    @Test
    void localRelayWithoutAuthenticationCanStart() {
        assertThatCode(() -> new RequiredRuntimeSettings(localRelay())).doesNotThrowAnyException();
    }
}
