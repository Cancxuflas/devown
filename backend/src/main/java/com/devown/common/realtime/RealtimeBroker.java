package com.devown.common.realtime;

import com.mongodb.client.MongoChangeStreamCursor;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.model.Aggregates;
import com.mongodb.client.model.Filters;
import com.mongodb.client.model.IndexOptions;
import com.mongodb.client.model.Indexes;
import com.mongodb.client.model.changestream.ChangeStreamDocument;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bson.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.util.Date;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Envío en tiempo real a un usuario. El broker de Spring solo conoce las conexiones de su propio proceso: cuando
 * hay varias instancias de la API (REALTIME_CLUSTER=true), cada envío se guarda en MongoDB y todas lo reciben por un
 * change stream, de modo que lo entrega la que tenga conectado al usuario. Los change streams necesitan un
 * replica set (Atlas lo es; el MongoDB de docker-compose, no).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RealtimeBroker {

    static final String COLLECTION = "realtimeEvents";

    private final SimpMessagingTemplate broker;
    private final MongoTemplate mongo;
    private final JsonMapper json;

    @Value("${app.realtime.cluster:false}")
    private boolean cluster;

    private volatile boolean running;
    private Thread listener;

    public void send(String userId, String queue, Object payload) {
        if (!cluster) {
            broker.convertAndSendToUser(userId, queue, payload);
            return;
        }
        mongo.getCollection(COLLECTION).insertOne(new Document("userId", userId).append("queue", queue)
                .append("payload", json.writeValueAsString(payload)).append("createdAt", new Date()));
    }

    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        if (!cluster || running) {
            return;
        }
        running = true;
        listener = Thread.ofPlatform().daemon().name("realtime-listener").start(this::listen);
    }

    @PreDestroy
    public void stop() {
        running = false;
        if (listener != null) {
            listener.interrupt();
        }
    }

    private void listen() {
        boolean indexed = false;
        while (running) {
            try {
                MongoCollection<Document> events = mongo.getCollection(COLLECTION);
                if (!indexed) {
                    // Los eventos solo sirven para el envío: MongoDB los borra solo.
                    events.createIndex(Indexes.ascending("createdAt"), new IndexOptions().expireAfter(5L, TimeUnit.MINUTES));
                    indexed = true;
                }
                try (MongoChangeStreamCursor<ChangeStreamDocument<Document>> cursor = events
                        .watch(List.of(Aggregates.match(Filters.eq("operationType", "insert")))).cursor()) {
                    while (running) {
                        deliver(cursor.next().getFullDocument());
                    }
                }
            } catch (RuntimeException e) {
                if (!running) {
                    return;
                }
                // Lo que llegue mientras tanto no se pierde: sigue guardado y se ve al volver a cargar.
                log.warn("Se ha cortado la escucha en tiempo real, se reintenta: {}", e.getMessage());
                pause();
            }
        }
    }

    private void deliver(Document event) {
        try {
            broker.convertAndSendToUser(event.getString("userId"), event.getString("queue"),
                    json.readTree(event.getString("payload")));
        } catch (RuntimeException e) {
            log.warn("No se ha podido entregar un evento en tiempo real", e);
        }
    }

    private static void pause() {
        try {
            Thread.sleep(1000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
