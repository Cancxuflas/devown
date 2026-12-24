package com.devown.auth;

import com.devown.auth.GoogleTokenVerifier.GoogleUser;
import com.devown.common.config.AppProperties;
import com.devown.common.exception.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withBadRequest;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class GoogleTokenVerifierTest {

    private static final String TOKEN = "{\"aud\":\"mi-app\",\"sub\":\"1\"}";

    private final RestClient.Builder http = RestClient.builder();
    private final MockRestServiceServer google = MockRestServiceServer.bindTo(http).build();
    private final GoogleTokenVerifier verifier = new GoogleTokenVerifier(
            new AppProperties(null, null, null, null, null, new AppProperties.Google("mi-app")), http);

    @Test
    void aceptaUnTokenDeEstaAplicacion() {
        GoogleUser user = verify(TOKEN, user("a@gmail.com", true, ""));
        assertThat(user).isEqualTo(new GoogleUser("1", "a@gmail.com", "Ana", true));
        google.verify();
    }

    @Test
    void rechazaElTokenDeOtraAplicacion() {
        google.expect(requestTo(GoogleTokenVerifier.TOKEN_INFO))
                .andRespond(withSuccess("{\"aud\":\"otra-app\",\"sub\":\"1\"}", MediaType.APPLICATION_JSON));
        rejected("INVALID_GOOGLE_TOKEN");
    }

    @Test
    void rechazaElTokenCaducadoYElCorreoSinVerificar() {
        google.expect(requestTo(GoogleTokenVerifier.TOKEN_INFO)).andRespond(withBadRequest());
        rejected("INVALID_GOOGLE_TOKEN");
        google.reset();
        assertThatThrownBy(() -> verify(TOKEN, user("a@gmail.com", false, ""))).isInstanceOf(ApiException.class);
    }

    @Test
    void avisaSiGoogleNoResponde() {
        google.expect(requestTo(GoogleTokenVerifier.TOKEN_INFO)).andRespond(withServerError());
        rejected("GOOGLE_UNAVAILABLE");
    }

    @Test
    void soloGarantizaLosCorreosQueGestionaGoogle() {
        assertThat(verify(TOKEN, user("a@empresa.com", true, "")).ownsEmail()).isFalse();
        google.reset();
        assertThat(verify(TOKEN, user("a@empresa.com", true, ",\"hd\":\"empresa.com\"")).ownsEmail()).isTrue();
    }

    private GoogleUser verify(String token, String user) {
        google.expect(requestTo(GoogleTokenVerifier.TOKEN_INFO)).andRespond(withSuccess(token, MediaType.APPLICATION_JSON));
        google.expect(requestTo(GoogleTokenVerifier.USER_INFO)).andExpect(header("Authorization", "Bearer t"))
                .andRespond(withSuccess(user, MediaType.APPLICATION_JSON));
        return verifier.verify("t");
    }

    private void rejected(String code) {
        assertThatThrownBy(() -> verifier.verify("t")).isInstanceOfSatisfying(ApiException.class,
                e -> assertThat(e.getCode()).isEqualTo(code));
    }

    private static String user(String email, boolean verified, String extra) {
        return "{\"sub\":\"1\",\"name\":\"Ana\",\"email\":\"" + email + "\",\"email_verified\":" + verified + extra + "}";
    }
}
