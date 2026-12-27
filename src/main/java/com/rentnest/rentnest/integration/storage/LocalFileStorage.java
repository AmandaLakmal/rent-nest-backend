package com.rentnest.rentnest.integration.storage;

import com.rentnest.rentnest.config.AppProperties;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

/** Saves files in a folder on this computer. */
@Slf4j
@Component
public class LocalFileStorage implements FileStorage {
    private final Path folder;

    public LocalFileStorage(AppProperties properties) {
        this.folder = Path.of(properties.uploadDir()).toAbsolutePath().normalize();
    }

    @Override
    public void save(String key, byte[] content) {
        try {
            Files.createDirectories(folder);
            Files.write(path(key), content, StandardOpenOption.CREATE_NEW);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Override
    public Resource open(String key) {
        return new FileSystemResource(path(key));
    }

    @Override
    public void delete(String key) {
        try {
            Files.deleteIfExists(path(key));
        } catch (IOException e) {
            log.warn("Could not delete file {}", key, e);
        }
    }

    private Path path(String key) {
        Path path = folder.resolve(key).normalize();
        if (!folder.equals(path.getParent())) {
            throw new IllegalArgumentException("Bad file key");
        }
        return path;
    }
}
