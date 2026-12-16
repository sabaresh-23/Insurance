package com.sabaresh.insurance.document;

import org.springframework.core.io.Resource;

public interface DocumentStorage {

    void store(String storageKey, byte[] content);

    Resource load(String storageKey);

    void delete(String storageKey);
}
