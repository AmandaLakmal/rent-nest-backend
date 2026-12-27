package com.rentnest.rentnest.integration.storage;

import org.springframework.core.io.Resource;

/** Keeps uploaded files. Permission checks belong to the services, not here. */
public interface FileStorage {
    void save(String key, byte[] content);

    Resource open(String key);

    void delete(String key);
}
