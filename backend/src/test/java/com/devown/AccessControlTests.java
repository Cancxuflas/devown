package com.devown;

import com.devown.file.model.StoredFile;
import com.devown.user.model.PlatformRole;
import com.devown.user.model.User;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Privacidad, aislamiento entre organizaciones y permisos. */
class AccessControlTests extends ApiTestBase {

    @Test
    void everythingRequiresAuthentication() throws Exception {
        for (String path : List.of("/users/me", "/posts", "/opportunities", "/projects", "/conversations", "/notifications", "/admin/users")) {
            expect(null, "GET", path, null, 401);
        }
    }

    @Test
    void passwordsAreHashed() throws Exception {
        Account a = register("Hash");
        assertThat(mongo.findById(a.id(), User.class).getPasswordHash()).startsWith("$2");
    }

    @Test
    void cvFollowsItsVisibility() throws Exception {
        Account owner = register("Owner");
        Account viewer = register("Viewer");
        upload(owner, "cv.pdf", "no soy un pdf", 400);
        upload(owner, "cv.pdf", "%PDF-1.4 prueba", 200);

        String cv = "/users/" + owner.id() + "/cv";
        expect(viewer, "GET", cv, null, 404); // por defecto, solo contactos
        expect(viewer, "POST", "/network/follows/" + owner.id(), null, 204);
        expect(viewer, "GET", cv, null, 404); // seguir no da acceso
        expect(viewer, "POST", "/network/contacts/" + owner.id(), null, 200);
        expect(viewer, "POST", "/network/contacts/" + owner.id() + "/accept", null, 404); // no se acepta a sí mismo
        expect(viewer, "GET", cv, null, 404);
        expect(owner, "POST", "/network/contacts/" + viewer.id() + "/accept", null, 200);
        expect(viewer, "GET", cv, null, 200);
        expect(owner, "PATCH", "/users/me", "{\"cvVisibility\":\"PRIVATE\"}", 200);
        expect(viewer, "GET", cv, null, 404);
    }

    @Test
    void avatarFollowsProfileVisibility() throws Exception {
        Account owner = register("Owner");
        Account viewer = register("Viewer");
        String avatar = "/users/" + owner.id() + "/avatar";
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 1, 2, 3, 4};

        expect(viewer, "GET", avatar, null, 404);
        uploadAvatar(owner, "<svg onload=alert(1)>".getBytes(), 400);
        uploadAvatar(owner, new byte[2 * 1024 * 1024 + 1], 400);
        uploadAvatar(owner, png, 200);
        String first = read(viewer, "GET", "/users/" + owner.id(), null, 200, "$.avatarId");
        mvc.perform(get("/api/v1" + avatar).header("Authorization", "Bearer " + viewer.token()))
                .andExpect(status().isOk()).andExpect(content().contentType("image/png")).andExpect(content().bytes(png));
        expect(null, "GET", avatar, null, 401);

        uploadAvatar(owner, png, 200);
        assertThat((String) read(owner, "GET", "/users/me", null, 200, "$.avatarId")).isNotEqualTo(first);
        assertThat(mongo.findById(first, StoredFile.class)).isNull(); // la anterior se borra

        expect(owner, "PATCH", "/users/me", "{\"profileVisibility\":\"PRIVATE\"}", 200);
        expect(viewer, "GET", avatar, null, 404);
        expect(owner, "GET", avatar, null, 200);
        expect(owner, "DELETE", "/users/me/avatar", null, 200);
        expect(owner, "GET", avatar, null, 404);
    }

    @Test
    void connectionsShowOnProfileUntilRemoved() throws Exception {
        Account owner = register("Conectada");
        Account viewer = register("Visita");
        String github = "/users/me/connections/GITHUB";
        expect(owner, "PUT", github, "{\"url\":\"https://malo.example/x\"}", 400);
        expect(owner, "PUT", "/users/me/connections/OTRO", "{\"url\":\"ana\"}", 400);
        expect(owner, "PUT", github, "{\"url\":\"github.com/ana-dev\"}", 200);
        // Editar el resto del perfil no las toca
        expect(owner, "PATCH", "/users/me", "{\"headline\":\"Backend\"}", 200);
        assertThat((String) read(viewer, "GET", "/users/" + owner.id(), null, 200, "$.connections.GITHUB"))
                .isEqualTo("https://github.com/ana-dev");
        expect(owner, "DELETE", github, null, 200);
        assertThat((java.util.Map<?, ?>) read(viewer, "GET", "/users/" + owner.id(), null, 200, "$.connections")).isEmpty();
    }

    @Test
    void blockHidesProfileAndPosts() throws Exception {
        Account a = register("Ana");
        Account b = register("Blas");
        String post = read(a, "POST", "/posts", "{\"content\":\"Hola\"}", 201, "$.id");
        expect(b, "POST", "/posts/" + post + "/like", null, 200);
        expect(b, "POST", "/posts/" + post + "/comments", "{\"content\":\"Bien\"}", 201);
        expect(b, "DELETE", "/posts/" + post, null, 403);
        expect(a, "POST", "/network/blocks/" + b.id(), null, 204);
        expect(b, "GET", "/users/" + a.id(), null, 404);
        expect(b, "POST", "/posts/" + post + "/like", null, 404);
        expect(b, "POST", "/network/follows/" + a.id(), null, 404);
        expect(b, "POST", "/conversations", "{\"userId\":\"" + a.id() + "\",\"content\":\"Hola\"}", 404);
    }

    @Test
    void contactOnlyPostsStayPrivate() throws Exception {
        Account a = register("Ana");
        Account b = register("Blas");
        expect(a, "POST", "/posts", "{\"content\":\"Solo contactos\",\"visibility\":\"CONTACTS\"}", 201);
        expect(b, "POST", "/network/follows/" + a.id(), null, 204);
        call(b, "GET", "/posts?author=" + a.id(), null).andExpect(jsonPath("$.totalElements").value(0));
        call(b, "GET", "/posts", null).andExpect(jsonPath("$.totalElements").value(0));
        expect(a, "POST", "/network/contacts/" + b.id(), null, 200);
        expect(b, "POST", "/network/contacts/" + a.id() + "/accept", null, 200);
        call(b, "GET", "/posts", null).andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void organizationsAreIsolated() throws Exception {
        Account north = register("Norte");
        Account south = register("Sur");
        String orgA = read(north, "POST", "/organizations", "{\"name\":\"Estudio Norte\"}", 201, "$.id");
        String orgB = read(south, "POST", "/organizations", "{\"name\":\"Estudio Sur\"}", 201, "$.id");
        expect(south, "GET", "/organizations/" + orgA, null, 404);
        expect(south, "GET", "/organizations/" + orgA + "/members", null, 404);
        expect(south, "PUT", "/organizations/" + orgA + "/plan", "{\"plan\":\"BUSINESS\"}", 404);
        expect(south, "POST", "/opportunities", opportunity("Ajena", 1, ",\"organizationId\":\"" + orgA + "\""), 404);
        expect(south, "POST", "/projects", "{\"name\":\"Ajeno\",\"organizationId\":\"" + orgA + "\"}", 404);
        String internal = read(north, "POST", "/opportunities", opportunity("Interna", 1,
                ",\"visibility\":\"ORGANIZATION\",\"organizationId\":\"" + orgA + "\""), 201, "$.id");
        expect(south, "GET", "/opportunities/" + internal, null, 404);
        String project = read(north, "POST", "/projects", "{\"name\":\"Interno\",\"organizationId\":\"" + orgA + "\"}", 201, "$.id");
        expect(south, "GET", "/projects/" + project, null, 404);
        assertThat((List<String>) read(south, "GET", "/organizations", null, 200, "$[*].id")).containsExactly(orgB);
    }

    @Test
    void customRolesCannotEscalate() throws Exception {
        Account owner = register("Owner");
        Account hr = register("Hr");
        Account worker = register("Worker");
        String org = read(owner, "POST", "/organizations", "{\"name\":\"Agencia\"}", 201, "$.id");
        String roles = "/organizations/" + org + "/roles";
        String hrRole = "{\"name\":\"RRHH\",\"permissions\":[\"MEMBERS_INVITE\",\"MEMBERS_MANAGE_ROLES\"]}";
        expect(owner, "POST", roles, hrRole, 403); // plan Free
        expect(owner, "PUT", "/organizations/" + org + "/plan", "{\"plan\":\"BUSINESS\"}", 200);
        String hrRoleId = read(owner, "POST", roles, hrRole, 201, "$.id");
        String adminId = ((List<String>) read(owner, "GET", roles, null, 200, "$[?(@.name=='ADMIN')].id")).get(0);
        String memberId = ((List<String>) read(owner, "GET", roles, null, 200, "$[?(@.name=='MEMBER')].id")).get(0);

        String members = "/organizations/" + org + "/members";
        expect(owner, "POST", members, invite(hr, hrRoleId), 201);
        expect(hr, "POST", "/organizations/" + org + "/invitations/accept", null, 204);
        expect(hr, "POST", members, invite(worker, adminId), 403);
        expect(hr, "POST", members, invite(worker, memberId), 201);
        expect(worker, "POST", "/organizations/" + org + "/invitations/accept", null, 204);
        expect(hr, "PATCH", members + "/" + worker.id(), "{\"roleId\":\"" + adminId + "\"}", 403);
        expect(hr, "POST", roles, "{\"name\":\"Jefe\",\"permissions\":[\"PROJECTS_MANAGE\"]}", 403);
        expect(hr, "PUT", roles + "/" + hrRoleId, hrRole, 403);
        expect(owner, "DELETE", roles + "/" + hrRoleId, null, 409);
        expect(worker, "POST", members, invite(owner, memberId), 403);
    }

    @Test
    void onlyAdminsModerateAndSuspensionIsImmediate() throws Exception {
        Account admin = register("Admin");
        Account bad = register("Bad");
        Account reporter = register("Reporter");
        String post = read(bad, "POST", "/posts", "{\"content\":\"Spam\"}", 201, "$.id");
        String report = "{\"targetType\":\"POST\",\"targetId\":\"" + post + "\",\"reason\":\"Es spam\"}";
        expect(reporter, "POST", "/reports", report, 201);
        expect(reporter, "POST", "/reports", report, 409);
        expect(admin, "GET", "/admin/reports", null, 403);

        mongo.updateFirst(Query.query(Criteria.where("_id").is(admin.id())), new Update().set("role", PlatformRole.ADMIN), User.class);
        String token = read(null, "POST", "/auth/login",
                "{\"email\":\"" + admin.email() + "\",\"password\":\"Devown1234\"}", 200, "$.accessToken");
        Account root = new Account(admin.id(), token, admin.email());
        String id = read(root, "GET", "/admin/reports", null, 200, "$.content[0].id");
        expect(root, "POST", "/admin/reports/" + id + "/resolve", "{\"removeContent\":true,\"suspendUser\":true}", 204);
        expect(reporter, "POST", "/posts/" + post + "/like", null, 404);
        expect(bad, "GET", "/users/me", null, 401);
    }

    private static String invite(Account who, String roleId) {
        return "{\"email\":\"" + who.email() + "\",\"roleId\":\"" + roleId + "\"}";
    }

    private void uploadAvatar(Account who, byte[] content, int expected) throws Exception {
        mvc.perform(multipart(org.springframework.http.HttpMethod.PUT, "/api/v1/users/me/avatar")
                .file(new MockMultipartFile("file", "foto.png", "image/png", content))
                .header("Authorization", "Bearer " + who.token())).andExpect(status().is(expected));
    }

    private void upload(Account who, String name, String content, int expected) throws Exception {
        mvc.perform(multipart(org.springframework.http.HttpMethod.PUT, "/api/v1/users/me/cv")
                .file(new MockMultipartFile("file", name, "application/pdf", content.getBytes()))
                .header("Authorization", "Bearer " + who.token())).andExpect(status().is(expected));
    }
}
