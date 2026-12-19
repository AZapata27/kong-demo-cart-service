package io.quind.demo.cart.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CorrelationIdFilterTest {

    @Test
    void keepsKongCorrelationIdAsIs() {
        assertThat(CorrelationIdFilter.sanitize("6f1c2a4e-1d2b-4c3d-9e8f-0a1b2c3d4e5f#42"))
                .isEqualTo("6f1c2a4e-1d2b-4c3d-9e8f-0a1b2c3d4e5f#42");
    }

    @Test
    void dropsBlankValues() {
        assertThat(CorrelationIdFilter.sanitize(null)).isNull();
        assertThat(CorrelationIdFilter.sanitize("  ")).isNull();
    }

    @Test
    void removesControlCharactersAndCapsLength() {
        assertThat(CorrelationIdFilter.sanitize("abc\r\nFAKE LOG LINE")).isEqualTo("abcFAKE LOG LINE");
        assertThat(CorrelationIdFilter.sanitize("x".repeat(500))).hasSize(128);
    }
}
