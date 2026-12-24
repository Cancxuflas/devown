package com.devown;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.converter.StringMessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import java.lang.reflect.Type;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

class ChatTests extends ApiTestBase {

    @LocalServerPort
    int port;

    @Test
    void messageRequestsNeedAcceptance() throws Exception {
        Account a = register("Ana");
        Account b = register("Blas");
        Account c = register("Carla");
        String id = start(a, b);
        String messages = "/conversations/" + id + "/messages";
        expect(a, "POST", messages, "{\"content\":\"¿Hola?\"}", 403);
        expect(c, "GET", messages, null, 404);
        expect(c, "POST", messages, "{\"content\":\"Intruso\"}", 404);
        call(b, "GET", "/conversations/" + id, null)
                .andExpect(jsonPath("$.status").value("REQUEST")).andExpect(jsonPath("$.canRespond").value(true))
                .andExpect(jsonPath("$.unread").value(true));
        expect(a, "POST", "/conversations/" + id + "/accept", null, 409);
        expect(b, "POST", "/conversations/" + id + "/accept", null, 200);
        expect(a, "POST", messages, "{\"content\":\"Gracias\"}", 201);
        expect(b, "POST", "/network/blocks/" + a.id(), null, 204);
        expect(a, "POST", messages, "{\"content\":\"Otra vez\"}", 403);
    }

    @Test
    void messagesArriveInRealTimeOnlyToParticipants() throws Exception {
        Account a = register("Ana");
        Account b = register("Blas");
        Account c = register("Carla");
        String id = start(a, b);
        expect(b, "POST", "/conversations/" + id + "/accept", null, 200);

        BlockingQueue<String> forB = new LinkedBlockingQueue<>();
        BlockingQueue<String> forC = new LinkedBlockingQueue<>();
        StompSession sessionA = connect(a.token());
        subscribe(connect(b.token()), "/user/queue/messages", forB);
        subscribe(connect(c.token()), "/user/queue/messages", forC);
        Thread.sleep(500); // la suscripción no tiene confirmación

        StompHeaders headers = new StompHeaders();
        headers.setDestination("/app/chat.send");
        headers.set("content-type", "application/json");
        sessionA.send(headers, "{\"conversationId\":\"" + id + "\",\"content\":\"En directo\"}");
        assertThat(forB.poll(5, TimeUnit.SECONDS)).contains("En directo");
        assertThat(forC.poll(500, TimeUnit.MILLISECONDS)).isNull();
    }

    @Test
    void socketRejectsMissingTokenAndForeignQueues() throws Exception {
        assertThatThrownBy(() -> connect(null)).isInstanceOf(Exception.class);
        assertThatThrownBy(() -> connect("falso")).isInstanceOf(Exception.class);
        StompSession session = connect(register("Ana").token());
        subscribe(session, "/queue/messages-user", new LinkedBlockingQueue<>());
        long limit = System.currentTimeMillis() + 5000;
        while (session.isConnected() && System.currentTimeMillis() < limit) {
            Thread.sleep(50);
        }
        assertThat(session.isConnected()).isFalse();
    }

    private String start(Account from, Account to) throws Exception {
        return read(from, "POST", "/conversations", "{\"userId\":\"" + to.id() + "\",\"content\":\"Hola\"}", 201, "$.id");
    }

    private StompSession connect(String token) throws Exception {
        WebSocketStompClient client = new WebSocketStompClient(new StandardWebSocketClient());
        client.setMessageConverter(new RawConverter());
        StompHeaders headers = new StompHeaders();
        if (token != null) {
            headers.set("Authorization", "Bearer " + token);
        }
        return client.connectAsync("ws://localhost:" + port + "/ws", new WebSocketHttpHeaders(), headers,
                new StompSessionHandlerAdapter() {
                }).get(5, TimeUnit.SECONDS);
    }

    private static void subscribe(StompSession session, String destination, BlockingQueue<String> target) {
        session.subscribe(destination, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return String.class;
            }

            @Override
            public void handleFrame(StompHeaders headers, Object payload) {
                target.add((String) payload);
            }
        });
    }

    /** Envía y recibe el JSON como texto. */
    private static class RawConverter extends StringMessageConverter {
        RawConverter() {
            super(java.nio.charset.StandardCharsets.UTF_8);
            setStrictContentTypeMatch(false);
        }

        @Override
        protected boolean supportsMimeType(org.springframework.messaging.MessageHeaders headers) {
            return true;
        }
    }
}
