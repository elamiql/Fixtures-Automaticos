package com.calendarsync.integration.sports;

import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class SportsProviderRegistry {

    private final Map<String, AbstractSportsProvider> providers;

    public SportsProviderRegistry(List<AbstractSportsProvider> providerList) {
        this.providers = providerList.stream()
                .collect(Collectors.toUnmodifiableMap(
                        p -> p.providerKey().toLowerCase(Locale.ROOT),
                        Function.identity()
                ));
    }

    public AbstractSportsProvider getProvider(String providerKey) {
        if (providerKey == null || providerKey.isBlank()) {
            throw new IllegalArgumentException("El proveedor del catálogo no puede estar vacío.");
        }
        AbstractSportsProvider provider = providers.get(providerKey.toLowerCase(Locale.ROOT));
        if (provider == null) {
            throw new IllegalArgumentException("Proveedor deportivo no soportado: " + providerKey);
        }
        return provider;
    }

    public List<String> availableProviders() {
        return List.copyOf(providers.keySet());
    }
}
