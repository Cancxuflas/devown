package com.devown;

import com.devown.common.seed.DemoData;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.query.Query;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DemoDataTests extends ApiTestBase {

    @Autowired
    DemoData demo;

    @Test
    void loadsOnceIsLabelledAndCanBeRemoved() throws Exception {
        Account real = register("Ana");
        demo.load();
        demo.load();
        assertThat(mongo.count(new Query(), "users")).isEqualTo(13);

        List<String> authors = read(real, "GET", "/posts?discover=true&size=50", null, 200, "$.content[*].author.displayName");
        assertThat(authors).hasSize(11).allMatch(name -> name.endsWith("(demo)"));
        List<String> titles = read(real, "GET", "/opportunities?size=50", null, 200, "$.content[*].title");
        assertThat(titles).hasSize(6).allMatch(title -> title.startsWith("[Ejemplo]"));
        List<String> people = read(real, "GET", "/users?size=50", null, 200, "$.content[*].id");
        assertThat(people).hasSizeGreaterThanOrEqualTo(12);
        for (String id : people) {
            expect(real, "GET", "/users/" + id, null, 200);
            expect(real, "GET", "/users/" + id + "/reviews", null, 200);
            expect(real, "GET", "/users/" + id + "/history", null, 200);
        }
        expect(null, "POST", "/auth/login", "{\"email\":\"nora@demo.devown.invalid\",\"password\":\"Devown1234\"}", 401);

        demo.remove();
        assertThat(mongo.count(new Query(), "users")).isEqualTo(1);
        assertThat(mongo.count(new Query(), "posts")).isZero();
        assertThat(mongo.count(new Query(), "reviews")).isZero();
    }
}
