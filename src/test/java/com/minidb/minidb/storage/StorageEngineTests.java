package com.minidb.minidb.storage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import com.minidb.minidb.btree.BTreeStorage;
import com.minidb.minidb.engine.IndexManager;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertTrue;

class StorageEngineTests {

    @TempDir
    Path temporaryDirectory;

    @Test
    void writesSchemaTypeFile() {
        Map<String, List<String>> schemaTypes = new HashMap<>();
        schemaTypes.put("users", List.of("INT", "TEXT"));
        StorageEngine.saveTypes(schemaTypes);

        File typeFile = new File("data/schema_types.json");
        assertTrue(typeFile.exists());
    }

    @Test
    void storesPersistenceFilesInsideConfiguredDataDirectory() {
        String previousDirectory = System.getProperty("forgedb.data-dir");
        System.setProperty("forgedb.data-dir", temporaryDirectory.toString());
        try {
            Map<String, List<String>> schemas = Map.of("users", List.of("id", "name"));
            Map<String, List<List<String>>> tables = Map.of("users", List.of(List.of("1", "Ada")));
            StorageEngine.save(schemas, tables);
            StorageEngine.saveTypes(Map.of("users", List.of("INT", "TEXT")));
            BTreeStorage.saveTree("users", tables.get("users"));

            IndexManager indexManager = new IndexManager();
            indexManager.createIndex("users", "id", schemas.get("users"), tables.get("users"));

            assertTrue(Files.exists(temporaryDirectory.resolve("schemas.json")));
            assertTrue(Files.exists(temporaryDirectory.resolve("tables.json")));
            assertTrue(Files.exists(temporaryDirectory.resolve("schema_types.json")));
            assertTrue(Files.exists(temporaryDirectory.resolve("btree").resolve("users.json")));
            assertTrue(Files.exists(temporaryDirectory.resolve("indexes").resolve("meta.json")));
        } finally {
            if (previousDirectory == null) {
                System.clearProperty("forgedb.data-dir");
            } else {
                System.setProperty("forgedb.data-dir", previousDirectory);
            }
        }
    }
}
