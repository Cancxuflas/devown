package com.devown.auth;

import com.devown.common.config.AppProperties;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.nio.charset.StandardCharsets;

/** Correo con el código para recuperar la contraseña. */
@Slf4j
@Service
@RequiredArgsConstructor
public class ResetMailService {

    private final JavaMailSender mail;
    private final AppProperties props;

    /**
     * Se envía en segundo plano: si la respuesta tardase más cuando la cuenta existe, se podría averiguar
     * qué correos están registrados.
     */
    public void send(String to, String name, String code) {
        if (!props.mail().enabled()) {
            log.warn("Correo sin configurar: falta MAIL_USERNAME en .env");
            return;
        }
        Thread.startVirtualThread(() -> {
            try {
                mail.send(message(to, name, code));
            } catch (MailException | MessagingException e) {
                log.error("No se ha podido enviar el correo de recuperación: {}", e.getMessage());
            }
        });
    }

    private MimeMessage message(String to, String name, String code) throws MessagingException {
        // El código va tras la almohadilla para que el navegador no lo mande a ningún servidor.
        String link = props.mail().webUrl() + "/acceso#codigo=" + code;
        int minutes = props.jwt().resetMinutes();
        String text = """
                Hola, %s:

                Para elegir una contraseña nueva en Devown, abre este enlace:
                %s

                O escribe este código en la aplicación:
                %s

                Caduca en %d minutos y solo sirve una vez. Si no lo has pedido tú, ignora este correo.
                """.formatted(name, link, code, minutes);
        String html = """
                <div style="background:#f4f3e9;padding:32px 16px;font-family:Arial,sans-serif;color:#22231e">
                  <div style="max-width:480px;margin:0 auto;background:#ffffff;border:2px solid #22231e">
                    <div style="background:#22231e;color:#c4da72;padding:18px 24px;font:bold 26px 'Courier New',monospace">devown_</div>
                    <div style="padding:24px;font-size:16px;line-height:1.5">
                      <p style="margin-top:0">Hola, %s:</p>
                      <p>Has pedido recuperar tu contraseña. Pulsa el botón para elegir una nueva:</p>
                      <p><a href="%s" style="display:inline-block;background:#c4da72;color:#22231e;padding:12px 20px;font-weight:bold;text-decoration:none">Elegir contraseña nueva</a></p>
                      <p>O escribe este código en la aplicación:</p>
                      <p style="background:#e8e9df;padding:12px;font-family:'Courier New',monospace;word-break:break-all">%s</p>
                      <p style="font-size:14px;color:#5f6254;margin-bottom:0">Caduca en %d minutos y solo sirve una vez. Si no lo has pedido tú, ignora este correo.</p>
                    </div>
                  </div>
                </div>
                """.formatted(HtmlUtils.htmlEscape(name), HtmlUtils.htmlEscape(link), code, minutes);

        MimeMessage message = mail.createMimeMessage();
        MimeMessageHelper helper = new MimeMessageHelper(message, true, StandardCharsets.UTF_8.name());
        helper.setFrom(props.mail().from());
        helper.setTo(to);
        helper.setSubject("Recupera tu contraseña de Devown");
        helper.setText(text, html);
        return message;
    }
}
