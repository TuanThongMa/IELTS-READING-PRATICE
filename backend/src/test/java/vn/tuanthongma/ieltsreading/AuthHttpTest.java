package vn.tuanthongma.ieltsreading;

import com.jayway.jsonpath.JsonPath;
import java.net.CookieManager;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.jdbc.Sql;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:auth_http_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa", "spring.datasource.password=", "spring.datasource.driver-class-name=org.h2.Driver",
        "spring.flyway.target=1", "pdf-import.worker-enabled=false", "spring.mail.username=test@example.com"
})
@Sql(scripts = "/db/migration/V27__create_pending_registrations.sql", executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS)
class AuthHttpTest {
    @LocalServerPort private int port;
    @Autowired private JdbcTemplate jdbc;
    @MockitoBean private JavaMailSender mail;
    private final HttpClient client = HttpClient.newBuilder().cookieHandler(new CookieManager()).build();
    private String token;

    @BeforeEach
    void fetchCsrf() throws Exception {
        var response = client.send(HttpRequest.newBuilder(uri("/auth/csrf")).GET().build(), HttpResponse.BodyHandlers.ofString());
        token = JsonPath.read(response.body(), "$.token");
    }

    @Test
    void onlyVerifiedRegistrationCanLogIn() throws Exception {
        assertEquals(400, start("name@example").statusCode());
        String email = "learner@example.com";
        String id = begin(email);
        String code = deliveredCode(email);
        assertEquals(429, start(email.toUpperCase()).statusCode());
        assertEquals(401, login(email));
        assertEquals(400, confirm(id, wrongCode(code)));
        assertEquals(201, confirm(id, code));
        assertEquals(410, confirm(id, code));
        assertEquals(409, start(email.toUpperCase()).statusCode());
        assertEquals(200, login(email));
        var me = client.send(HttpRequest.newBuilder(uri("/me")).GET().build(), HttpResponse.BodyHandlers.ofString());
        assertEquals("LEARNER", JsonPath.read(me.body(), "$.role"));
    }

    @Test
    void resendReplacesCodeAndFailedAttemptsPersist() throws Exception {
        String email = "resend@example.com";
        String oldId = begin(email);
        String oldCode = deliveredCode(email);
        jdbc.update("UPDATE pending_registrations SET resend_after = CURRENT_TIMESTAMP WHERE email_normalized = ?", email);
        clearInvocations(mail);
        String id = begin(email);
        String code = deliveredCode(email);
        assertEquals(410, confirm(oldId, oldCode));
        for (int i = 1; i < 5; i++) assertEquals(400, confirm(id, wrongCode(code)));
        assertEquals(429, confirm(id, wrongCode(code)));
        assertEquals(429, confirm(id, code));
        assertEquals(401, login(email));
    }

    @Test
    void expiredCodesAndDeliveryFailuresDoNotCreateUsers() throws Exception {
        String email = "expired@example.com";
        String id = begin(email);
        String code = deliveredCode(email);
        jdbc.update("UPDATE pending_registrations SET expires_at = CURRENT_TIMESTAMP WHERE email_normalized = ?", email);
        assertEquals(410, confirm(id, code));
        assertEquals(401, login(email));
        doThrow(new MailSendException("unavailable")).when(mail).send(any(SimpleMailMessage.class));
        assertEquals(503, start("failed@example.com").statusCode());
        reset(mail);
        assertEquals(202, start("failed@example.com").statusCode());
    }

    private URI uri(String path) { return URI.create("http://localhost:" + port + path); }

    private String wrongCode(String code) { return "000000".equals(code) ? "000001" : "000000"; }

    private String deliveredCode(String email) {
        var message = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mail).send(message.capture());
        assertArrayEquals(new String[] {email}, message.getValue().getTo());
        var match = Pattern.compile("[0-9]{6}").matcher(message.getValue().getText());
        assertTrue(match.find());
        return match.group();
    }

    private String begin(String email) throws Exception {
        var response = start(email);
        assertEquals(202, response.statusCode());
        return JsonPath.read(response.body(), "$.challengeId");
    }

    private HttpResponse<String> start(String email) throws Exception {
        return post("/auth/register", """
                {"email":"%s","password":"sample-password-123","displayName":"Test"}
                """.formatted(email));
    }

    private int login(String email) throws Exception {
        return post("/auth/sessions", """
                {"email":"%s","password":"sample-password-123"}
                """.formatted(email)).statusCode();
    }

    private int confirm(String id, String code) throws Exception {
        return post("/auth/register/verify", """
                {"challengeId":"%s","code":"%s"}
                """.formatted(id, code)).statusCode();
    }

    private HttpResponse<String> post(String path, String body) throws Exception {
        var request = HttpRequest.newBuilder(uri(path)).header("Content-Type", "application/json")
                .header("X-CSRF-TOKEN", token).POST(HttpRequest.BodyPublishers.ofString(body)).build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
