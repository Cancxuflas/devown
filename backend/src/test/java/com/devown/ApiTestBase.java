package com.devown;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Base de las pruebas de la API. Necesitan MongoDB en marcha: usan la base de datos devown_test
 * (o la de MONGODB_TEST_URI) y borran su contenido al empezar.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.data.mongodb.auto-index-creation=true")
@AutoConfigureMockMvc
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
abstract class ApiTestBase {

    record Account(String id, String token, String email) {
    }

    @Autowired
    MockMvc mvc;
    @Autowired
    MongoTemplate mongo;

    @BeforeAll
    void cleanDatabase() {
        if (!mongo.getDb().getName().contains("test")) {
            throw new IllegalStateException("Las pruebas solo se ejecutan sobre una base de datos de test");
        }
        mongo.getCollectionNames().stream().filter(c -> !c.startsWith("system."))
                .forEach(c -> mongo.remove(new Query(), c));
    }

    Account register(String name) throws Exception {
        String email = name.toLowerCase() + System.nanoTime() + "@example.com";
        String body = body(call(null, "POST", "/auth/register",
                "{\"email\":\"%s\",\"password\":\"Devown1234\",\"displayName\":\"%s\"}".formatted(email, name))
                .andExpect(status().isCreated()));
        return new Account(JsonPath.read(body, "$.user.id"), JsonPath.read(body, "$.accessToken"), email);
    }

    ResultActions call(Account who, String method, String path, String json) throws Exception {
        MockHttpServletRequestBuilder r = request(HttpMethod.valueOf(method), java.net.URI.create("/api/v1" + path));
        if (who != null) {
            r.header("Authorization", "Bearer " + who.token());
        }
        if (json != null) {
            r.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mvc.perform(r);
    }

    /** Hace la llamada, comprueba el estado y devuelve un valor de la respuesta. */
    <T> T read(Account who, String method, String path, String json, int status, String jsonPath) throws Exception {
        return JsonPath.read(body(call(who, method, path, json).andExpect(status().is(status))), jsonPath);
    }

    void expect(Account who, String method, String path, String json, int status) throws Exception {
        call(who, method, path, json).andExpect(status().is(status));
    }

    static String body(ResultActions r) throws Exception {
        return r.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    static String opportunity(String title, int slots, String extra) {
        return """
                {"title":"%s","description":"Descripción","skills":["Angular"],"budgetCents":450000,"slots":%d,"remote":true%s}
                """.formatted(title, slots, extra);
    }
}
