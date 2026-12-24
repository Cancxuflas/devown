package com.devown.user.model;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Sitios que se pueden enlazar desde el perfil. Solo se admiten sus páginas de usuario. */
public enum ConnectionType {
    GITHUB("https://github.com/", "(?:www\\.)?github\\.com/", "[a-z0-9][a-z0-9-]{0,38}"),
    GITLAB("https://gitlab.com/", "(?:www\\.)?gitlab\\.com/", "[a-z0-9_][a-z0-9_.-]{0,254}"),
    LINKEDIN("https://www.linkedin.com/in/", "(?:[a-z]{2,3}\\.)?linkedin\\.com/in/", "[\\p{L}\\p{N}_%-]{3,100}");

    private final String base;
    private final Pattern link;
    private final Pattern username;

    ConnectionType(String base, String site, String user) {
        this.base = base;
        this.link = Pattern.compile("(?:https?://)?" + site + "(" + user + ")/?(?:[?#].*)?", Pattern.CASE_INSENSITIVE);
        this.username = Pattern.compile("@?(" + user + ")", Pattern.CASE_INSENSITIVE);
    }

    /** Convierte un enlace o un nombre de usuario en el enlace definitivo; vacío si no es de este sitio. */
    public Optional<String> profileUrl(String value) {
        String v = value.trim();
        Matcher m = link.matcher(v);
        if (m.matches()) {
            return Optional.of(base + m.group(1));
        }
        m = username.matcher(v);
        // Con un punto y sin barra es más probable un dominio a medias que un usuario
        return m.matches() && !v.contains(".") ? Optional.of(base + m.group(1)) : Optional.empty();
    }
}
