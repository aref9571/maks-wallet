package io.github.aref9571.maks.user;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.aref9571.maks.TestcontainersConfiguration;
import io.github.aref9571.maks.config.AdminProperties;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class AdminBootstrapTest {

    private static final String EMAIL = "admin@example.com";
    private static final String PASSWORD = "a long admin password";

    private final Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder(4);

    @Autowired private UserRepository userRepository;

    @Autowired private JdbcTemplate jdbcTemplate;

    @Test
    void createsAdminWhenNoneExists() throws Exception {
        bootstrap(EMAIL, PASSWORD).run(null);

        User admin = userRepository.findByEmail(EMAIL).orElseThrow();
        assertThat(admin.role()).isEqualTo(Role.ADMIN);
        assertThat(passwordEncoder.matches(PASSWORD, admin.passwordHash())).isTrue();
    }

    @Test
    void doesNotCreateASecondAdminOnTheNextStart() throws Exception {
        AdminBootstrap bootstrap = bootstrap(EMAIL, PASSWORD);

        bootstrap.run(null);
        bootstrap.run(null);

        assertThat(adminCount()).isEqualTo(1);
    }

    @Test
    void createsNothingWhenConfigurationIsBlank() throws Exception {
        bootstrap("", "").run(null);

        assertThat(adminCount()).isZero();
    }

    private AdminBootstrap bootstrap(String email, String password) {
        return new AdminBootstrap(
                userRepository, passwordEncoder, clock, new AdminProperties(email, password));
    }

    private int adminCount() {
        return jdbcTemplate.queryForObject(
                "select count(*) from users where role = 'ADMIN'", Integer.class);
    }
}
