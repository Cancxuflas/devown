package com.devown.auth;

import com.devown.common.config.AppProperties;
import com.devown.common.exception.ApiException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;

/** Pregunta a Google de quién es un token de acceso y comprueba que se emitió para esta aplicación. */
@Component
public class GoogleTokenVerifier {

    static final String TOKEN_INFO = "https://oauth2.googleapis.com/tokeninfo";
    static final String USER_INFO = "https://openidconnect.googleapis.com/v1/userinfo";

    /**
     * @param ownsEmail Google gestiona ese correo (Gmail o Workspace), así que garantiza quién es su dueño ahora
     */
    public record GoogleUser(String id, String email, String name, boolean ownsEmail) {
    }

    private final AppProperties props;
    private final RestClient http;

    @Autowired
    public GoogleTokenVerifier(AppProperties props) {
        this(props, RestClient.builder().requestFactory(requests()));
    }

    GoogleTokenVerifier(AppProperties props, RestClient.Builder http) {
        this.props = props;
        this.http = http.build();
    }

    private static JdkClientHttpRequestFactory requests() {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        factory.setReadTimeout(Duration.ofSeconds(10));
        return factory;
    }

    public GoogleUser verify(String accessToken) {
        if (!props.google().enabled()) {
            throw ApiException.badRequest("GOOGLE_NOT_CONFIGURED", "El acceso con Google no está disponible");
        }
        try {
            // Sin esta comprobación valdría el token que el usuario hubiera dado a cualquier otra web.
            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("access_token", accessToken);
            Map<?, ?> token = http.post().uri(TOKEN_INFO).contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form).retrieve().body(Map.class);
            if (token == null || !props.google().clientId().equals(token.get("aud"))) {
                throw invalid();
            }
            Map<?, ?> user = http.get().uri(USER_INFO).headers(h -> h.setBearerAuth(accessToken)).retrieve().body(Map.class);
            return toUser(token, user);
        } catch (HttpClientErrorException e) {
            throw invalid();
        } catch (RestClientException e) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "GOOGLE_UNAVAILABLE", "Google no responde. Inténtalo de nuevo");
        }
    }

    private static GoogleUser toUser(Map<?, ?> token, Map<?, ?> user) {
        if (user == null || !(user.get("sub") instanceof String id) || !id.equals(token.get("sub"))
                || !(user.get("email") instanceof String email) || email.isBlank()
                || !"true".equals(String.valueOf(user.get("email_verified")))) {
            throw invalid();
        }
        boolean ownsEmail = email.toLowerCase(Locale.ROOT).endsWith("@gmail.com") || user.get("hd") != null;
        return new GoogleUser(id, email, user.get("name") instanceof String name ? name : null, ownsEmail);
    }

    private static ApiException invalid() {
        return ApiException.unauthorized("INVALID_GOOGLE_TOKEN", "No se ha podido comprobar tu cuenta de Google");
    }
}
