package com.sabaresh.insurance.document;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.PathResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.UUID;

@Component
public class LocalFileDocumentStorage implements DocumentStorage {

    private final Path root;

    public LocalFileDocumentStorage(
            @Value("${app.document.storage-directory:./data/documents}") String storageDirectory
    ) {
        this.root = Path.of(storageDirectory).toAbsolutePath().normalize();
        try {
            Files.createDirectories(root);
        } catch (IOException exception) {
            throw new DocumentStorageException("Could not initialize local document storage", exception);
        }
    }

    @Override
    public void store(String storageKey, byte[] content) {
        Path destination = resolve(storageKey);
        try {
            Files.write(destination, content, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE);
        } catch (IOException exception) {
            throw new DocumentStorageException("Could not store document", exception);
        }
    }

    @Override
    public Resource load(String storageKey) {
        Path source = resolve(storageKey);
        if (!Files.isRegularFile(source)) {
            throw new DocumentStorageException("Stored document is missing");
        }
        return new PathResource(source);
    }

    @Override
    public void delete(String storageKey) {
        try {
            Files.deleteIfExists(resolve(storageKey));
        } catch (IOException exception) {
            throw new DocumentStorageException("Could not remove incomplete document", exception);
        }
    }

    private Path resolve(String storageKey) {
        UUID parsedKey;
        try {
            parsedKey = UUID.fromString(storageKey);
        } catch (IllegalArgumentException | NullPointerException exception) {
            throw new DocumentStorageException("Invalid document storage key");
        }
        if (!parsedKey.toString().equalsIgnoreCase(storageKey)) {
            throw new DocumentStorageException("Invalid document storage key");
        }
        return root.resolve(parsedKey.toString());
    }
}
