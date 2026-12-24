package com.devown.user;

import com.devown.common.exception.ApiException;
import com.devown.user.dto.RepositoryDto;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GithubServiceTest {

    private final RestClient.Builder http = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(http).build();
    private final GithubService github = new GithubService(null, http);

    @Test
    void muestraLosPropiosPorEstrellasYSoloPreguntaUnaVez() {
        server.expect(ExpectedCount.once(), requestTo(startsWith("https://api.github.com/users/ana/repos")))
                .andRespond(withSuccess("[" + repo("pocas", 1, false) + "," + repo("copia", 99, true) + "," + repo("muchas", 5, false) + "]",
                        MediaType.APPLICATION_JSON));
        assertThat(github.ofAccount("ana")).extracting(RepositoryDto::name).containsExactly("muchas", "pocas");
        assertThat(github.ofAccount("ana")).hasSize(2);
        server.verify();
    }

    @Test
    void distingueCuentaInexistenteDeGithubCaido() {
        server.expect(requestTo(startsWith("https://api.github.com/users/nadie"))).andRespond(withStatus(HttpStatus.NOT_FOUND));
        server.expect(requestTo(startsWith("https://api.github.com/users/ana"))).andRespond(withStatus(HttpStatus.FORBIDDEN));
        assertThat(github.ofAccount("nadie")).isEmpty();
        assertThatThrownBy(() -> github.ofAccount("ana")).isInstanceOf(ApiException.class);
    }

    private static String repo(String name, int stars, boolean fork) {
        return """
                {"name":"%s","description":null,"html_url":"https://github.com/ana/%s","language":"Java","stargazers_count":%d,
                "fork":%b,"private":false,"pushed_at":"2026-01-01T00:00:00Z"}""".formatted(name, name, stars, fork);
    }
}
