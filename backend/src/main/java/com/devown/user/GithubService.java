package com.devown.user;

import com.devown.common.exception.ApiException;
import com.devown.user.dto.RepositoryDto;
import com.devown.user.model.ConnectionType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Repositorios destacados de quien tiene GitHub en su perfil. Sin clave, GitHub solo admite 60 consultas por hora
 * desde cada servidor, así que cada resultado se guarda una hora en memoria.
 */
@Service
public class GithubService {

    private static final int SHOWN = 6;
    private static final int MAX_CACHED = 1000;
    private static final Duration FRESH = Duration.ofHours(1);

    private record Cached(List<RepositoryDto> list, Instant at) {
    }

    private final UserService users;
    private final RestClient http;
    private final Map<String, Cached> cache = new ConcurrentHashMap<>();

    @Autowired
    public GithubService(UserService users) {
        this(users, RestClient.builder().requestFactory(requests()));
    }

    GithubService(UserService users, RestClient.Builder http) {
        this.users = users;
        this.http = http.baseUrl("https://api.github.com").build();
    }

    private static JdkClientHttpRequestFactory requests() {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build());
        factory.setReadTimeout(Duration.ofSeconds(10));
        return factory;
    }

    /** Los ve quien puede ver el perfil. */
    public List<RepositoryDto> repositories(String userId, String viewerId) {
        String link = users.requireVisible(userId, viewerId).getConnections().get(ConnectionType.GITHUB);
        return link == null ? List.of() : ofAccount(link.substring(link.lastIndexOf('/') + 1).toLowerCase());
    }

    List<RepositoryDto> ofAccount(String account) {
        Cached cached = cache.get(account);
        if (cached != null && cached.at().plus(FRESH).isAfter(Instant.now())) {
            return cached.list();
        }
        List<RepositoryDto> list;
        try {
            list = featured(http.get().uri("/users/{account}/repos?type=owner&sort=pushed&per_page=100", account)
                    .retrieve().body(new ParameterizedTypeReference<List<Map<String, Object>>>() { }));
        } catch (HttpClientErrorException.NotFound e) {
            list = List.of();
        } catch (RestClientException e) {
            if (cached != null) {
                return cached.list(); // mejor algo antiguo que nada
            }
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "GITHUB_UNAVAILABLE", "GitHub no responde ahora mismo");
        }
        if (cache.size() >= MAX_CACHED) {
            cache.clear();
        }
        cache.put(account, new Cached(list, Instant.now()));
        return list;
    }

    /** Los suyos (no copias de otros) con más estrellas y, a igualdad, los más recientes. */
    private static List<RepositoryDto> featured(List<Map<String, Object>> repositories) {
        if (repositories == null) {
            return List.of();
        }
        return repositories.stream()
                .filter(r -> !Boolean.TRUE.equals(r.get("fork")) && !Boolean.TRUE.equals(r.get("private")))
                .filter(r -> String.valueOf(r.get("html_url")).startsWith("https://github.com/"))
                .map(r -> new RepositoryDto((String) r.get("name"), (String) r.get("description"), (String) r.get("html_url"),
                        (String) r.get("language"), r.get("stargazers_count") instanceof Number n ? n.intValue() : 0,
                        r.get("pushed_at") instanceof String date ? Instant.parse(date) : Instant.EPOCH))
                .sorted(Comparator.comparingInt(RepositoryDto::stars).thenComparing(RepositoryDto::updatedAt).reversed())
                .limit(SHOWN).toList();
    }
}
