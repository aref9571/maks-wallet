package io.github.aref9571.maks.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.aref9571.maks.TestcontainersConfiguration;
import io.github.aref9571.maks.user.User;
import io.github.aref9571.maks.user.UserRepository;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(TestcontainersConfiguration.class)
class AccountRepositoryTest {

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);

    @Autowired private AccountRepository accountRepository;

    @Autowired private UserRepository userRepository;

    @Autowired private JdbcTemplate jdbcTemplate;

    private User anna;
    private Account main;

    @BeforeEach
    void saveAnnaWithAnAccount() {
        anna =
                userRepository.saveAndFlush(
                        User.register("anna@example.com", "hash", "Anna Smith", CLOCK));
        main =
                accountRepository.saveAndFlush(
                        Account.openCustomer(anna.id(), "WA0000000018", "Main", CLOCK));
    }

    @Test
    void findsAnAccountOnlyForItsOwner() {
        assertThat(accountRepository.findByIdAndUserId(main.id(), anna.id())).isPresent();
        assertThat(accountRepository.findByIdAndUserId(main.id(), UUID.randomUUID())).isEmpty();
    }

    @Test
    void rejectsNegativeCustomerBalance() {
        assertThatThrownBy(() ->
                        jdbcTemplate.update(
                                "UPDATE accounts SET balance_minor = -1 WHERE id = ?", main.id()))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("accounts_balance_non_negative_ck");
    }

    @Test
    void rejectsCustomerAccountWithoutOwner() {
        assertThatThrownBy(() ->
                        jdbcTemplate.update(
                                "UPDATE accounts SET user_id = NULL WHERE id = ?", main.id()))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("accounts_owner_ck");
    }

    @Test
    void rejectsSameNameInDifferentCaseForOneUser() {
        Account duplicate = Account.openCustomer(anna.id(), "WA0000000026", "main", CLOCK);

        assertThatThrownBy(() -> accountRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("accounts_user_id_lower_name_uq");
    }
}
