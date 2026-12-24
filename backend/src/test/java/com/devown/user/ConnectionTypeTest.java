package com.devown.user;

import com.devown.user.model.ConnectionType;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class ConnectionTypeTest {

    @ParameterizedTest
    @CsvSource({
            "GITHUB, https://github.com/ana-dev, https://github.com/ana-dev",
            "GITHUB, http://www.github.com/ana-dev/?tab=repositories, https://github.com/ana-dev",
            "GITHUB, ' @ana-dev ', https://github.com/ana-dev",
            "GITLAB, gitlab.com/ana.dev, https://gitlab.com/ana.dev",
            "LINKEDIN, https://es.linkedin.com/in/ana-pérez-1/, https://www.linkedin.com/in/ana-pérez-1",
            "GITHUB, https://malo.example/ana,",
            "GITHUB, https://github.com.malo.example/ana,",
            "GITHUB, https://github.com@malo.example/ana,",
            "GITHUB, javascript:alert(1),",
            "GITHUB, https://github.com/ana/repositorio,",
            "GITHUB, github.com,",
            "GITLAB, github.com,",
            "LINKEDIN, https://www.linkedin.com/company/devown,",
    })
    void soloAceptaPerfilesDeCadaSitio(ConnectionType type, String value, String url) {
        assertThat(type.profileUrl(value).orElse(null)).isEqualTo(url);
    }
}
