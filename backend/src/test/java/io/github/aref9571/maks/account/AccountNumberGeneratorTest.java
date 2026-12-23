package io.github.aref9571.maks.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Random;
import org.junit.jupiter.api.Test;

class AccountNumberGeneratorTest {

    private final AccountNumberGenerator generator = new AccountNumberGenerator(new Random(1));

    @Test
    void createsWaNumberWithValidCheckDigit() {
        String number = generator.generate(taken -> false);

        assertThat(number).matches("WA\\d{10}");
        assertThat(Luhn.isValid(number.substring(2))).isTrue();
    }

    @Test
    void triesAgainWhenTheNumberIsTaken() {
        String first = new AccountNumberGenerator(new Random(1)).generate(taken -> false);

        String second = generator.generate(first::equals);

        assertThat(second).isNotEqualTo(first);
    }

    @Test
    void givesUpAfterFiveAttempts() {
        assertThatThrownBy(() -> generator.generate(taken -> true))
                .isInstanceOf(IllegalStateException.class);
    }
}
