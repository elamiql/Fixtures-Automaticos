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
    private volatile long lastLoadedTimestamp = -1L;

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
        refreshIfModified();
        return catalogs;
    }

    public Optional<CatalogDefinition> findByKey(String key) {
        if (key == null || key.isBlank()) {
            return Optional.empty();
        }
        refreshIfModified();
        return catalogs.stream()
                .filter(c -> c.key().equalsIgnoreCase(key))
                .findFirst();
    }

    public synchronized void reload() {
        this.catalogs = loadCatalogs();
    }

    private void refreshIfModified() {
        Resource resource = resolveResource();
        if (!resource.isFile()) {
            return;
        }
        try {
            long currentModified = resource.lastModified();
            if (currentModified > lastLoadedTimestamp) {
                synchronized (this) {
                    long recheck = resource.lastModified();
                    if (recheck > lastLoadedTimestamp) {
                        log.info("Cambio detectado en {}, recargando catálogos en caliente...", resource.getDescription());
                        this.catalogs = loadCatalogs();
                    }
                }
            }
        } catch (IOException e) {
            log.warn("No se pudo verificar la fecha de modificación de {}: {}", catalogLocation, e.getMessage());
        }
    }

    private Resource resolveResource() {
        Resource resource = resourceLoader.getResource(catalogLocation);
        if (!resource.exists()) {
            return resourceLoader.getResource(FALLBACK_CLASSPATH);
        }
        return resource;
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
            if (resource.isFile()) {
                this.lastLoadedTimestamp = resource.lastModified();
            }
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
                c.team(),
                c.displayName(),
                c.season(),
                c.category(),
                c.provider(),
                c.eventIdPrefix(),
                resolvedCalendarId,
                resolvedParams,
                c.phaseLabels()
        );
    }

    private String resolveValue(String value) {
        if (value == null) {
            return null;
        }
        return environment.resolvePlaceholders(value);
    }
}
