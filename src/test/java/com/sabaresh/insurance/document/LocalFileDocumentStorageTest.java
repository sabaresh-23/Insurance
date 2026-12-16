package com.sabaresh.insurance.document;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class LocalFileDocumentStorageTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void storesAndLoadsBytesUsingAnOpaqueUuidKey() throws Exception {
        LocalFileDocumentStorage storage = new LocalFileDocumentStorage(temporaryDirectory.toString());
        String key = UUID.randomUUID().toString();
        byte[] content = "%PDF-1.7".getBytes();

        storage.store(key, content);

        assertArrayEquals(content, storage.load(key).getInputStream().readAllBytes());
    }

    @Test
    void rejectsTraversalAndRemovesSpecificStoredFiles() throws Exception {
        LocalFileDocumentStorage storage = new LocalFileDocumentStorage(temporaryDirectory.toString());
        assertThrows(DocumentStorageException.class, () -> storage.load("../outside"));

        String key = UUID.randomUUID().toString();
        storage.store(key, new byte[]{1, 2, 3});
        storage.delete(key);
        assertThrows(DocumentStorageException.class, () -> storage.load(key));
        try (var files = Files.list(temporaryDirectory)) {
            org.junit.jupiter.api.Assertions.assertEquals(0, files.count());
        }
    }
}
