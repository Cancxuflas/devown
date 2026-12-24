package com.devown;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Recorrido completo: publicar, seleccionar, acordar, trabajar, finalizar y valorar. */
class CollaborationFlowTests extends ApiTestBase {

    private static final String APPLY = "{\"message\":\"Me interesa\",\"amountCents\":100000,\"roleTitle\":\"Frontend\"}";

    @Test
    void fullCollaboration() throws Exception {
        Account lead = register("Lead");
        Account dev = register("Dev");
        Account outsider = register("Outsider");

        String opp = read(lead, "POST", "/opportunities", opportunity("Tienda", 1, ""), 201, "$.id");
        expect(lead, "POST", "/opportunities/" + opp + "/applications", APPLY, 409);
        String app = read(dev, "POST", "/opportunities/" + opp + "/applications", APPLY, 201, "$.id");
        expect(dev, "POST", "/opportunities/" + opp + "/applications", APPLY, 409);
        expect(dev, "POST", "/applications/" + app + "/accept", null, 403);
        expect(outsider, "POST", "/applications/" + app + "/accept", null, 404);

        String project = read(lead, "POST", "/applications/" + app + "/accept",
                "{\"amountCents\":120000,\"terms\":\"Pago al entregar\"}", 200, "$.projectId");
        assertThat((String) read(lead, "GET", "/opportunities/" + opp, null, 200, "$.status")).isEqualTo("FILLED");

        // Hasta aceptar las condiciones no ve el tablero; un tercero no ve ni que existe.
        expect(dev, "GET", "/projects/" + project + "/tasks", null, 403);
        expect(outsider, "GET", "/projects/" + project, null, 404);
        String agreement = read(dev, "GET", "/projects/" + project + "/agreements", null, 200, "$[0].id");
        expect(lead, "POST", "/projects/" + project + "/agreements/" + agreement + "/accept", null, 403);
        expect(dev, "POST", "/projects/" + project + "/agreements/" + agreement + "/accept", null, 200);

        String mine = read(lead, "POST", "/projects/" + project + "/tasks",
                "{\"title\":\"API\",\"assigneeId\":\"" + dev.id() + "\"}", 201, "$.id");
        String other = read(lead, "POST", "/projects/" + project + "/tasks", "{\"title\":\"Informe\"}", 201, "$.id");
        expect(dev, "POST", "/projects/" + project + "/tasks", "{\"title\":\"No\"}", 403);
        expect(dev, "PATCH", "/projects/" + project + "/tasks/" + other + "/state", "{\"state\":\"DONE\"}", 403);
        expect(dev, "PATCH", "/projects/" + project + "/tasks/" + mine + "/state", "{\"state\":\"DONE\"}", 200);
        // Nadie amplía sus propios permisos.
        expect(dev, "PATCH", "/projects/" + project + "/members/" + dev.id(), "{\"permissions\":[\"TASKS_MANAGE\"]}", 403);

        String base = "/api/v1/projects/" + project + "/deliverables";
        mvc.perform(multipart(base).file(new MockMultipartFile("file", "virus.exe", null, new byte[]{1}))
                .param("title", "Mal").header("Authorization", "Bearer " + dev.token())).andExpect(status().isBadRequest());
        String deliverable = com.jayway.jsonpath.JsonPath.read(body(mvc.perform(multipart(base)
                        .file(new MockMultipartFile("file", "api.zip", null, "contenido".getBytes()))
                        .param("title", "API v1").header("Authorization", "Bearer " + dev.token()))
                .andExpect(status().isCreated())), "$.id");
        expect(outsider, "GET", "/projects/" + project + "/deliverables/" + deliverable + "/file", null, 404);
        assertThat(body(call(lead, "GET", "/projects/" + project + "/deliverables/" + deliverable + "/file", null)
                .andExpect(status().isOk()))).isEqualTo("contenido");

        String review = "{\"recipientId\":\"" + dev.id() + "\",\"score\":5,\"comment\":\"Genial\"}";
        expect(lead, "POST", "/projects/" + project + "/reviews", review, 409);
        expect(lead, "POST", "/projects/" + project + "/finish", null, 409);
        expect(dev, "POST", "/projects/" + project + "/deliverables/" + deliverable + "/review", "{\"approved\":true}", 403);
        expect(lead, "POST", "/projects/" + project + "/deliverables/" + deliverable + "/review", "{\"approved\":true}", 200);
        expect(lead, "POST", "/projects/" + project + "/finish", null, 409);
        expect(dev, "POST", "/projects/" + project + "/finish?force=true", null, 403);
        expect(lead, "POST", "/projects/" + project + "/finish?force=true", null, 200);
        expect(lead, "POST", "/projects/" + project + "/tasks", "{\"title\":\"Tarde\"}", 409);

        expect(lead, "POST", "/projects/" + project + "/reviews", review, 201);
        expect(lead, "POST", "/projects/" + project + "/reviews", review, 409);
        expect(outsider, "POST", "/projects/" + project + "/reviews", review, 404);
        call(outsider, "GET", "/users/" + dev.id() + "/stats", null).andExpect(jsonPath("$.rating").value(5.0))
                .andExpect(jsonPath("$.completedProjects").value(1));
        call(outsider, "GET", "/users/" + dev.id() + "/history", null)
                .andExpect(jsonPath("$.content[0].projectName").value("Tienda"));
        call(lead, "GET", "/collaborators", null).andExpect(jsonPath("$[0].person.id").value(dev.id()));
    }

    @Test
    void agreementChangesNeedNewAcceptance() throws Exception {
        Account lead = register("Lead");
        Account dev = register("Dev");
        String opp = read(lead, "POST", "/opportunities", opportunity("Web", 1, ""), 201, "$.id");
        String invitation = read(lead, "POST", "/opportunities/" + opp + "/invitations", """
                {"userId":"%s","message":"Ven","roleTitle":"Backend","amountCents":50000}""".formatted(dev.id()), 201, "$.id");
        String project = read(dev, "POST", "/applications/" + invitation + "/accept", null, 200, "$.projectId");
        String agreements = "/projects/" + project + "/agreements";
        assertThat((String) read(dev, "GET", agreements, null, 200, "$[0].status")).isEqualTo("ACCEPTED");

        String change = "{\"userId\":\"" + dev.id() + "\",\"amountCents\":70000}";
        assertThat((String) read(lead, "POST", agreements, change, 403, "$.error")).isEqualTo("PLAN_LIMIT");
        expect(lead, "PUT", "/users/me/plan", "{\"plan\":\"PRO\"}", 200);
        String v2 = read(lead, "POST", agreements, change, 201, "$[0].id");
        // La versión anterior sigue vigente mientras no se acepte la nueva.
        assertThat((List<String>) read(dev, "GET", agreements, null, 200, "$[*].status")).containsExactly("PROPOSED", "ACCEPTED");
        expect(lead, "POST", agreements + "/" + v2 + "/accept", null, 403);
        assertThat((List<String>) read(dev, "POST", agreements + "/" + v2 + "/accept", null, 200, "$[*].status"))
                .containsExactly("ACCEPTED", "SUPERSEDED");
    }

    @Test
    void rejectingInitialTermsFreesTheSlot() throws Exception {
        Account lead = register("Lead");
        Account dev = register("Dev");
        String opp = read(lead, "POST", "/opportunities", opportunity("Logo", 1, ""), 201, "$.id");
        String app = read(dev, "POST", "/opportunities/" + opp + "/applications", APPLY, 201, "$.id");
        String project = read(lead, "POST", "/applications/" + app + "/accept", null, 200, "$.projectId");
        String agreement = read(dev, "GET", "/projects/" + project + "/agreements", null, 200, "$[0].id");
        expect(dev, "POST", "/projects/" + project + "/agreements/" + agreement + "/reject", null, 200);
        expect(dev, "GET", "/projects/" + project, null, 404);
        call(lead, "GET", "/opportunities/" + opp, null)
                .andExpect(jsonPath("$.status").value("OPEN")).andExpect(jsonPath("$.freeSlots").value(1));
        expect(dev, "POST", "/opportunities/" + opp + "/applications", APPLY, 201);
    }

    @Test
    void simultaneousAcceptancesDoNotExceedSlots() throws Exception {
        Account lead = register("Lead");
        String opp = read(lead, "POST", "/opportunities", opportunity("App", 1, ""), 201, "$.id");
        List<Callable<Integer>> calls = new java.util.ArrayList<>();
        for (int i = 0; i < 4; i++) {
            String app = read(register("Dev" + i), "POST", "/opportunities/" + opp + "/applications", APPLY, 201, "$.id");
            calls.add(() -> call(lead, "POST", "/applications/" + app + "/accept", null).andReturn().getResponse().getStatus());
        }
        try (ExecutorService pool = Executors.newFixedThreadPool(4)) {
            List<Integer> results = new java.util.ArrayList<>();
            for (var f : pool.invokeAll(calls)) {
                results.add(f.get());
            }
            assertThat(results).containsOnlyOnce(200).allMatch(s -> s == 200 || s == 409);
        }
    }

    @Test
    void freePlanLimitsAndBudgetFilter() throws Exception {
        Account user = register("Free");
        for (int i = 0; i < 3; i++) {
            expect(user, "POST", "/opportunities", opportunity("Proyecto " + i, 1, ""), 201);
        }
        expect(user, "POST", "/opportunities", opportunity("De más", 1, ""), 403);
        expect(user, "GET", "/opportunities?minBudget=100", null, 403);
        expect(user, "GET", "/stats/me", null, 403);
        expect(user, "PUT", "/users/me/plan", "{\"plan\":\"PRO\"}", 200);
        expect(user, "POST", "/opportunities", opportunity("Ahora sí", 1, ""), 201);
        expect(user, "GET", "/opportunities?minBudget=100&skill=angular&remote=true&q=ahora", null, 200);
        expect(user, "GET", "/stats/me", null, 200);
    }
}
