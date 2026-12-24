package com.devown;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Comprueba que el contexto de Spring arranca (usa src/test/resources/application.properties).
 * No necesita MongoDB en marcha porque la conexión es perezosa y los índices están desactivados en test.
 */
@SpringBootTest
class BackendApplicationTests {

    @Test
    void contextLoads() {
    }

}
