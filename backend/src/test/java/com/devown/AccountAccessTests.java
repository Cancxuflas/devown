package com.devown;

import com.devown.auth.GoogleTokenVerifier;
import com.devown.auth.GoogleTokenVerifier.GoogleUser;
import com.devown.user.model.User;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.io.ByteArrayOutputStream;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Recuperación por correo y acceso con Google. No se conecta a ningún servicio externo. */
@TestPropertySource(properties = {"app.mail.from=devown@example.com", "app.mail.web-url=http://web.test", "app.google.client-id=cliente"})
class AccountAccessTests extends ApiTestBase {

    @MockitoBean
    JavaMailSender mail;
    @MockitoBean
    GoogleTokenVerifier google;

    @BeforeEach
    void realMessages() {
        when(mail.createMimeMessage()).thenAnswer(i -> new MimeMessage((Session) null));
    }

    @Test
    void resetCodeArrivesByMailAndWorksOnce() throws Exception {
        Account a = register("Ana");
        expect(null, "POST", "/auth/forgot-password", "{\"email\":\"nadie@example.com\"}", 202);
        expect(null, "POST", "/auth/forgot-password", "{\"email\":\"" + a.email() + "\"}", 202);
        expect(null, "POST", "/auth/forgot-password", "{\"email\":\"" + a.email() + "\"}", 202);

        ArgumentCaptor<MimeMessage> sent = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mail, after(500).times(1)).send(sent.capture()); // ni al desconocido ni dos veces seguidas
        assertThat(sent.getValue().getAllRecipients()[0].toString()).isEqualTo(a.email());

        String reset = "{\"token\":\"" + code(sent.getValue()) + "\",\"newPassword\":\"Nueva12345\"}";
        expect(null, "POST", "/auth/reset-password", reset, 204);
        expect(null, "POST", "/auth/reset-password", reset, 400);
        expect(null, "POST", "/auth/login", login(a.email(), "Devown1234"), 401);
        expect(null, "POST", "/auth/login", login(a.email(), "Nueva12345"), 200);
    }

    @Test
    void googleCreatesAnAccountAndRecognisesItLater() throws Exception {
        when(google.verify("t1")).thenReturn(new GoogleUser("g1", "Nueva@gmail.com", "Nueva Persona", true));
        when(google.verify("t2")).thenReturn(new GoogleUser("g1", "otro@gmail.com", "Nueva Persona", true));
        String id = read(null, "POST", "/auth/google", "{\"accessToken\":\"t1\"}", 200, "$.user.id");
        assertThat((String) read(null, "POST", "/auth/google", "{\"accessToken\":\"t2\"}", 200, "$.user.id")).isEqualTo(id);
        User user = mongo.findById(id, User.class);
        assertThat(user.getEmail()).isEqualTo("nueva@gmail.com");
        // Sin contraseña no se entra, tampoco con la del hash falso
        expect(null, "POST", "/auth/login", login("nueva@gmail.com", "devown-dummy-password"), 401);
    }

    @Test
    void linkingExpelsWhoeverRegisteredWithSomeoneElsesMail() throws Exception {
        Account squatter = register("Intruso");
        String refresh = read(null, "POST", "/auth/login", login(squatter.email(), "Devown1234"), 200, "$.refreshToken");
        when(google.verify("dudoso")).thenReturn(new GoogleUser("g2", squatter.email(), "Titular", false));
        when(google.verify("titular")).thenReturn(new GoogleUser("g2", squatter.email(), "Titular", true));

        expect(null, "POST", "/auth/google", "{\"accessToken\":\"dudoso\"}", 409);
        assertThat((String) read(null, "POST", "/auth/google", "{\"accessToken\":\"titular\"}", 200, "$.user.id")).isEqualTo(squatter.id());
        expect(null, "POST", "/auth/login", login(squatter.email(), "Devown1234"), 401);
        expect(null, "POST", "/auth/refresh", "{\"refreshToken\":\"" + refresh + "\"}", 401);
    }

    @Test
    void linkingKeepsAVerifiedPassword() throws Exception {
        Account a = register("Vera");
        User user = mongo.findById(a.id(), User.class);
        user.setEmailVerified(true);
        mongo.save(user);
        when(google.verify("vera")).thenReturn(new GoogleUser("g3", a.email(), "Vera", true));
        expect(null, "POST", "/auth/google", "{\"accessToken\":\"vera\"}", 200);
        expect(null, "POST", "/auth/login", login(a.email(), "Devown1234"), 200);
    }

    private static String login(String email, String password) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
    }

    private static String code(MimeMessage message) throws Exception {
        message.saveChanges();
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        message.writeTo(out);
        String raw = out.toString().replace("=\r\n", "").replace("=3D", "=");
        Matcher m = Pattern.compile("http://web\\.test/acceso#codigo=([\\w-]{43})").matcher(raw);
        assertThat(m.find()).isTrue();
        return m.group(1);
    }
}
