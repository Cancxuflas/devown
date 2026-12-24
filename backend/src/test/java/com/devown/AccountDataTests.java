package com.devown;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Set;
import java.util.zip.ZipInputStream;

import static org.assertj.core.api.Assertions.assertThat;

/** Compatibilidad con las oportunidades, copia de los datos y borrado de la cuenta. */
class AccountDataTests extends ApiTestBase {

    private static final String PASSWORD = "{\"confirmation\":\"Devown1234\"}";

    @Test
    void bestMatchGoesFirst() throws Exception {
        Account company = register("Empresa");
        Account pro = register("Pro");
        expect(pro, "PATCH", "/users/me", "{\"skills\":[\"Java\",\"Spring\"]}", 200);
        String both = publish(company, "\"java\",\"spring\"");
        String half = publish(company, "\"java\",\"figma\"");
        String none = publish(company, "\"figma\"");

        List<String> order = read(pro, "GET", "/opportunities?bestMatch=true&size=50", null, 200, "$.content[*].id");
        assertThat(order.stream().filter(Set.of(both, half, none)::contains)).containsExactly(both, half, none);
        assertThat((List<String>) read(pro, "GET", "/opportunities/" + half, null, 200, "$.matchedSkills")).containsExactly("java");
        assertThat((Object) read(company, "GET", "/opportunities/" + half, null, 200, "$.matchedSkills")).isNull();
        // Sin compatibilidad se mantiene el orden por fecha, y las páginas no se solapan
        assertThat((String) read(pro, "GET", "/opportunities?size=1", null, 200, "$.content[0].id")).isEqualTo(none);
        assertThat((String) read(pro, "GET", "/opportunities?bestMatch=true&size=1&page=1", null, 200, "$.content[0].id")).isEqualTo(half);
    }

    @Test
    void skillFiltersAcceptSeveral() throws Exception {
        Account company = register("Filtra");
        Account one = register("Una");
        Account two = register("Dos");
        expect(one, "PATCH", "/users/me", "{\"skills\":[\"C++\"]}", 200);
        expect(two, "PATCH", "/users/me", "{\"skills\":[\"C++\",\"Rust\"]}", 200);
        String cpp = publish(company, "\"c++\"");
        String rust = publish(company, "\"rust\"");
        // Una oportunidad vale si pide alguna; un profesional, si las tiene todas
        assertThat((List<String>) read(one, "GET", "/opportunities?skill=C%2B%2B,rust", null, 200, "$.content[*].id"))
                .containsExactlyInAnyOrder(cpp, rust);
        assertThat((List<String>) read(one, "GET", "/opportunities?skill=rust", null, 200, "$.content[*].id")).containsExactly(rust);
        assertThat((List<String>) read(company, "GET", "/users?skill=c%2B%2B", null, 200, "$.content[*].id"))
                .containsExactlyInAnyOrder(one.id(), two.id());
        assertThat((List<String>) read(company, "GET", "/users?skill=c%2B%2B,rust", null, 200, "$.content[*].id")).containsExactly(two.id());
    }

    @Test
    void exportHasMyDataAndNothingSecret() throws Exception {
        Account me = register("Exporta");
        Account other = register("Otra");
        expect(me, "POST", "/posts", "{\"content\":\"Mi publicación\"}", 201);
        expect(me, "POST", "/network/follows/" + other.id(), null, 204);
        String chat = read(me, "POST", "/conversations", message(other, "Texto mío"), 201, "$.id");
        expect(other, "POST", "/conversations", message(me, "Texto ajeno"), 201);
        expect(null, "GET", "/users/me/export", null, 401);

        byte[] zip = call(me, "GET", "/users/me/export", null).andReturn().getResponse().getContentAsByteArray();
        String json;
        try (ZipInputStream in = new ZipInputStream(new ByteArrayInputStream(zip))) {
            assertThat(in.getNextEntry().getName()).isEqualTo("datos.json");
            json = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        assertThat((String) JsonPath.read(json, "$.perfil.email")).isEqualTo(me.email());
        assertThat((String) JsonPath.read(json, "$.publicaciones[0].content")).isEqualTo("Mi publicación");
        assertThat((String) JsonPath.read(json, "$.mensajesEnviados[0].para")).isEqualTo("Otra");
        assertThat((String) JsonPath.read(json, "$.siguiendo[0].persona")).isEqualTo("Otra");
        assertThat(json).doesNotContain("Texto ajeno", "$2a$", "passwordHash", other.email());
        assertThat(chat).isNotBlank();
    }

    @Test
    void deletingRemovesMyDataAndKeepsWhatBelongsToOthers() throws Exception {
        Account me = register("Seva");
        Account other = register("Queda");
        expect(me, "POST", "/posts", "{\"content\":\"Adiós\"}", 201);
        String post = read(other, "POST", "/posts", "{\"content\":\"Hola\"}", 201, "$.id");
        expect(me, "POST", "/posts/" + post + "/like", null, 200);
        expect(me, "POST", "/posts/" + post + "/comments", "{\"content\":\"Bien\"}", 201);
        String chat = read(me, "POST", "/conversations", message(other, "Nos vemos"), 201, "$.id");
        String mine = publish(me, "\"java\"");
        expect(other, "POST", "/opportunities/" + mine + "/applications", "{\"message\":\"Me interesa\"}", 201);

        expect(me, "POST", "/users/me/delete", "{\"confirmation\":\"otra-clave\"}", 400);
        expect(me, "GET", "/users/me", null, 200);
        expect(me, "POST", "/users/me/delete", PASSWORD, 204);

        expect(me, "GET", "/users/me", null, 401);
        expect(null, "POST", "/auth/login", "{\"email\":\"" + me.email() + "\",\"password\":\"Devown1234\"}", 401);
        expect(other, "GET", "/users/" + me.id(), null, 404);
        expect(other, "GET", "/opportunities/" + mine, null, 404);
        assertThat((Integer) read(other, "GET", "/posts?author=" + other.id(), null, 200, "$.content[0].likes")).isZero();
        assertThat((Integer) read(other, "GET", "/posts?author=" + other.id(), null, 200, "$.content[0].comments")).isZero();
        assertThat((List<String>) read(other, "GET", "/applications/mine", null, 200, "$.content[*].state")).containsExactly("REJECTED");
        // El mensaje sigue siendo de quien lo recibió, sin el nombre
        assertThat((String) read(other, "GET", "/conversations/" + chat + "/messages", null, 200, "$.content[0].sender.displayName"))
                .isEqualTo("Usuario no disponible");
        expect(other, "POST", "/conversations/" + chat + "/messages", "{\"content\":\"¿Hola?\"}", 403);
        // El correo queda libre
        expect(null, "POST", "/auth/register",
                "{\"email\":\"" + me.email() + "\",\"password\":\"Devown1234\",\"displayName\":\"Vuelve\"}", 201);
    }

    @Test
    void responsibleOfATeamMustFinishFirst() throws Exception {
        Account lead = register("Lider");
        Account member = register("Miembro");
        String project = read(lead, "POST", "/projects", "{\"name\":\"Web\"}", 201, "$.id");
        expect(lead, "POST", "/projects/" + project + "/members",
                "{\"userId\":\"" + member.id() + "\",\"title\":\"Dev\",\"amountCents\":0,\"terms\":\"Ok\"}", 201);
        expect(lead, "POST", "/users/me/delete", PASSWORD, 409);
        expect(member, "POST", "/users/me/delete", PASSWORD, 204); // un miembro sí puede irse
        assertThat((List<?>) read(lead, "GET", "/projects/" + project, null, 200, "$.members")).hasSize(1);
        assertThat((List<String>) read(lead, "GET", "/projects/" + project + "/activity", null, 200, "$.content[*].detail"))
                .anyMatch(d -> d.contains("Usuario no disponible")).noneMatch(d -> d.contains("Miembro"));
        expect(lead, "POST", "/users/me/delete", PASSWORD, 204);
    }

    @Test
    void organizationPassesToAnAdmin() throws Exception {
        Account owner = register("Duena");
        Account heir = register("Heredera");
        String org = read(owner, "POST", "/organizations", "{\"name\":\"Estudio\"}", 201, "$.id");
        List<String> member = read(owner, "GET", "/organizations/" + org + "/roles", null, 200, "$[?(@.name=='MEMBER')].id");
        List<String> admin = read(owner, "GET", "/organizations/" + org + "/roles", null, 200, "$[?(@.name=='ADMIN')].id");
        expect(owner, "POST", "/organizations/" + org + "/members",
                "{\"email\":\"" + heir.email() + "\",\"roleId\":\"" + member.get(0) + "\"}", 201);
        expect(heir, "POST", "/organizations/" + org + "/invitations/accept", null, 204);
        expect(owner, "POST", "/users/me/delete", PASSWORD, 409);
        expect(owner, "PATCH", "/organizations/" + org + "/members/" + heir.id(), "{\"roleId\":\"" + admin.get(0) + "\"}", 200);
        expect(owner, "POST", "/users/me/delete", PASSWORD, 204);
        assertThat((String) read(heir, "GET", "/organizations/" + org, null, 200, "$.myRoleName")).isEqualTo("OWNER");
        assertThat((String) read(heir, "GET", "/organizations/" + org, null, 200, "$.ownerId")).isEqualTo(heir.id());
    }

    private String publish(Account who, String skills) throws Exception {
        return read(who, "POST", "/opportunities", opportunity("Trabajo", 1, "").replace("\"Angular\"", skills), 201, "$.id");
    }

    private static String message(Account to, String text) {
        return "{\"userId\":\"" + to.id() + "\",\"content\":\"" + text + "\"}";
    }
}
