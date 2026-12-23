package com.calendarsync.integration.sports;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SportsProviderRegistryTest {

    @Test
    void resolvesProviderCaseInsensitivelyAndRejectsUnknown() {
        FixtureDownloadProvider provider = new FixtureDownloadProvider();
        SportsProviderRegistry registry = new SportsProviderRegistry(List.of(provider));

        assertThat(registry.getProvider("FixtureDownload")).isSameAs(provider);
        assertThat(registry.availableProviders()).containsExactly("fixturedownload");

        assertThatThrownBy(() -> registry.getProvider("desconocido"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Proveedor deportivo no soportado");
    }
}
