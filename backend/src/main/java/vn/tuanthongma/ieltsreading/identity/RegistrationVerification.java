package vn.tuanthongma.ieltsreading.identity;

import java.security.SecureRandom;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
class RegistrationVerification {
    private static final int MAX_ATTEMPTS = 5;
    private final SecureRandom random = new SecureRandom();
    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwords;
    private final JavaMailSender mail;
    private final String sender;

    RegistrationVerification(JdbcTemplate jdbc, PasswordEncoder passwords, JavaMailSender mail,
            @Value("${spring.mail.username:}") String sender) {
        this.jdbc = jdbc;
        this.passwords = passwords;
        this.mail = mail;
        this.sender = sender;
    }

    record Challenge(UUID challengeId, int resendAfterSeconds) {}
    private record Pending(String email, String normalized, String passwordHash, String name,
                           String codeHash, int attempts, OffsetDateTime expiresAt) {}

    Challenge start(String email, String normalized, String password, String name) {
        if (Boolean.TRUE.equals(jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM users WHERE email_normalized = ?)", Boolean.class, normalized))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        if (Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM pending_registrations WHERE email_normalized = ? AND resend_after > ?)
                """, Boolean.class, normalized, now))) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
        }

        UUID id = UUID.randomUUID();
        String code = String.format(Locale.ROOT, "%06d", random.nextInt(1_000_000));
        String codeHash = passwords.encode(code);
        String passwordHash = passwords.encode(password);
        var resendAfter = now.plusSeconds(60);
        var expiresAt = now.plusMinutes(10);
        int replaced = jdbc.update("""
                UPDATE pending_registrations SET challenge_id = ?, email = ?, display_name = ?, password_hash = ?,
                    code_hash = ?, failed_attempts = 0, resend_after = ?, expires_at = ?
                WHERE email_normalized = ? AND resend_after <= ?
                """, id, email, name, passwordHash, codeHash, resendAfter, expiresAt, normalized, now);
        if (replaced == 0) {
            try {
                jdbc.update("""
                        INSERT INTO pending_registrations
                            (challenge_id, email, display_name, password_hash, code_hash, resend_after, expires_at, email_normalized)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                        """, id, email, name, passwordHash, codeHash, resendAfter, expiresAt, normalized);
            } catch (DuplicateKeyException concurrentRequest) {
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
            }
        }

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(sender);
        message.setTo(email);
        message.setSubject("Mã xác nhận đăng ký IELTS Reading");
        message.setText("Mã xác nhận của bạn là " + code + ". Mã có hiệu lực trong 10 phút.\n"
                + "Nếu bạn không yêu cầu đăng ký, bạn có thể bỏ qua thư này.");
        try {
            mail.send(message);
        } catch (MailException failure) {
            jdbc.update("DELETE FROM pending_registrations WHERE challenge_id = ?", id);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Chưa thể gửi email xác nhận.");
        }
        return new Challenge(id, 60);
    }

    @Transactional
    public HttpStatus verify(UUID id, String code) {
        var rows = jdbc.query("""
                SELECT email, email_normalized, password_hash, display_name, code_hash, failed_attempts, expires_at
                FROM pending_registrations WHERE challenge_id = ? FOR UPDATE
                """, (row, index) -> new Pending(row.getString("email"), row.getString("email_normalized"),
                row.getString("password_hash"), row.getString("display_name"), row.getString("code_hash"),
                row.getInt("failed_attempts"), row.getObject("expires_at", OffsetDateTime.class)), id);
        if (rows.isEmpty()) return HttpStatus.GONE;
        Pending pending = rows.getFirst();
        if (!pending.expiresAt().isAfter(OffsetDateTime.now(ZoneOffset.UTC))) return HttpStatus.GONE;
        if (pending.attempts() >= MAX_ATTEMPTS) return HttpStatus.TOO_MANY_REQUESTS;
        if (!passwords.matches(code, pending.codeHash())) {
            jdbc.update("UPDATE pending_registrations SET failed_attempts = failed_attempts + 1 WHERE challenge_id = ?", id);
            return pending.attempts() + 1 == MAX_ATTEMPTS ? HttpStatus.TOO_MANY_REQUESTS : HttpStatus.BAD_REQUEST;
        }
        jdbc.update("""
                INSERT INTO users (email, email_normalized, password_hash, display_name, role, created_at, updated_at)
                VALUES (?, ?, ?, ?, 'LEARNER', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """, pending.email(), pending.normalized(), pending.passwordHash(), pending.name());
        jdbc.update("DELETE FROM pending_registrations WHERE challenge_id = ?", id);
        return HttpStatus.CREATED;
    }

    @Scheduled(initialDelay = 3600000, fixedDelay = 3600000)
    void removeExpired() {
        jdbc.update("DELETE FROM pending_registrations WHERE expires_at <= CURRENT_TIMESTAMP");
    }
}
