package com.calendarsync.sync;

import com.calendarsync.integration.sports.CatalogDefinition;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.env.Environment;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

@Component
public class CatalogLoader {

    private static final Logger log = LoggerFactory.getLogger(CatalogLoader.class);
    private static final String FALLBACK_CLASSPATH = "classpath:catalogs.json";

    private final ObjectMapper objectMapper;
    private final ResourceLoader resourceLoader;
    private final Environment environment;
    private final String catalogLocation;
    private volatile List<CatalogDefinition> catalogs;

    public CatalogLoader(
            ObjectMapper objectMapper,
            ResourceLoader resourceLoader,
            Environment environment,
            @Value("${app.catalogs.file:classpath:catalogs.json}") String catalogLocation
    ) {
        this.objectMapper = objectMapper;
        this.resourceLoader = resourceLoader;
        this.environment = environment;
        this.catalogLocation = catalogLocation;
        this.catalogs = loadCatalogs();
    }

    public List<CatalogDefinition> findAll() {
        return catalogs;
    }

    public Optional<CatalogDefinition> findByKey(String key) {
        if (key == null || key.isBlank()) {
            return Optional.empty();
        }
        return catalogs.stream()
                .filter(c -> c.key().equalsIgnoreCase(key))
                .findFirst();
    }

    public void reload() {
        this.catalogs = loadCatalogs();
    }

    private List<CatalogDefinition> loadCatalogs() {
        Resource resource = resourceLoader.getResource(catalogLocation);
        if (!resource.exists()) {
            log.warn("No se encontró el archivo de catálogos '{}', usando fallback '{}'",
                    catalogLocation, FALLBACK_CLASSPATH);
            resource = resourceLoader.getResource(FALLBACK_CLASSPATH);
        }

        try (InputStream is = resource.getInputStream()) {
            List<CatalogDefinition> raw = objectMapper.readValue(is, new TypeReference<>() {});
            List<CatalogDefinition> resolved = raw.stream()
                    .map(this::resolvePlaceholders)
                    .toList();
            log.info("Se cargaron {} catálogos desde {}", resolved.size(), resource.getDescription());
            return resolved;
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo leer el archivo de catálogos: " + resource.getDescription(), e);
        }
    }

    private CatalogDefinition resolvePlaceholders(CatalogDefinition c) {
        String resolvedCalendarId = resolveValue(c.defaultCalendarId());
        if (resolvedCalendarId == null || resolvedCalendarId.isBlank()) {
            resolvedCalendarId = "primary";
        }
        Map<String, String> resolvedParams = c.params().entrySet().stream()
                .collect(Collectors.toMap(
                        Map.Entry::getKey,
                        entry -> resolveValue(entry.getValue())
                ));

        return new CatalogDefinition(
                c.key(),
                c.name(),
                c.season(),
                c.category(),
                c.provider(),
                c.eventIdPrefix(),
                resolvedCalendarId,
                resolvedParams
        );
    }

    private String resolveValue(String value) {
        if (value == null) {
            return null;
        }
        return environment.resolvePlaceholders(value);
    }
}
