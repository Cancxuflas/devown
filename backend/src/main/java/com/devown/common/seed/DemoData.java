package com.devown.common.seed;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Contenido de muestra para una web pública (resources/demo/demo.json), que convive con las cuentas reales.
 * DEMO_DATA=on lo carga una vez y DEMO_DATA=remove lo quita; con cualquier otro valor no hace nada.
 * Los nombres llevan «(demo)» para que nadie los tome por personas reales, y las cuentas no tienen contraseña:
 * no se puede entrar en ellas.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DemoData implements ApplicationRunner {

    private final MongoTemplate mongo;

    @Value("${app.demo:off}")
    private String mode;

    @Override
    public void run(ApplicationArguments args) throws IOException {
        if ("on".equalsIgnoreCase(mode)) {
            load();
        } else if ("remove".equalsIgnoreCase(mode)) {
            remove();
        }
    }

    public void load() throws IOException {
        Document data = read();
        // Los usuarios se guardan los últimos: si están, la carga anterior terminó.
        if (mongo.exists(byId(ids(data, "users")), "users")) {
            return;
        }
        for (String collection : data.keySet()) {
            for (Document document : data.getList(collection, Document.class)) {
                try {
                    mongo.insert(document, collection);
                } catch (DuplicateKeyException e) {
                    log.debug("Ya estaba en {}: {}", collection, document.get("_id"));
                }
            }
        }
        log.info("Datos de muestra cargados");
    }

    public void remove() throws IOException {
        Document data = read();
        for (String collection : data.keySet()) {
            mongo.remove(byId(ids(data, collection)), collection);
        }
        log.info("Datos de muestra eliminados");
    }

    private static Document read() throws IOException {
        return Document.parse(new ClassPathResource("demo/demo.json").getContentAsString(StandardCharsets.UTF_8));
    }

    private static List<Object> ids(Document data, String collection) {
        return data.getList(collection, Document.class).stream().map(d -> d.get("_id")).toList();
    }

    private static Query byId(List<Object> ids) {
        return Query.query(Criteria.where("_id").in(ids));
    }
}
