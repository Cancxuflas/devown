package com.devown.common.seed;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

/**
 * Carga los datos de ejemplo de database/seed (un JSON por colección) si se arranca con SEED_DATA=true.
 * Solo actúa sobre una base de datos sin usuarios: nunca modifica datos existentes.
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.seed.enabled", havingValue = "true")
public class SeedLoader implements ApplicationRunner {

    private final MongoTemplate mongo;

    @Value("${app.seed.path}")
    private String seedPath;

    @Override
    public void run(ApplicationArguments args) throws IOException {
        if (mongo.getCollection("users").countDocuments() > 0) {
            log.info("Ya hay usuarios: no se cargan los datos de ejemplo");
            return;
        }
        try (Stream<Path> files = Files.list(Path.of(seedPath))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".json")).sorted().toList()) {
                String collection = file.getFileName().toString().replace(".json", "");
                List<Document> documents = Document.parse("{\"items\":" + Files.readString(file) + "}")
                        .getList("items", Document.class);
                mongo.getCollection(collection).insertMany(documents);
                log.info("Datos de ejemplo: {} documentos en {}", documents.size(), collection);
            }
        }
    }
}
