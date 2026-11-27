package vn.tuanthongma.ieltsreading;

import java.util.Locale;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

final class TestLearners {
    private TestLearners() {}

    static void create(JdbcTemplate jdbc, String email, String password, String name) {
        jdbc.update("""
                INSERT INTO users (email, email_normalized, password_hash, display_name, role, created_at, updated_at)
                VALUES (?, ?, ?, ?, 'LEARNER', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
                """, email, email.toLowerCase(Locale.ROOT), new BCryptPasswordEncoder().encode(password), name);
    }
}
