package io.github.aref9571.maks.account;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class LuhnTest {

    @ParameterizedTest
    @CsvSource({"7992739871, 3", "1234, 4", "582, 7"})
    void calculatesTheCheckDigit(String digits, int expected) {
        assertThat(Luhn.checkDigit(digits)).isEqualTo(expected);
    }

    @Test
    void acceptsACorrectNumber() {
        assertThat(Luhn.isValid("12344")).isTrue();
    }

    @Test
    void rejectsOneWrongDigit() {
        assertThat(Luhn.isValid("12354")).isFalse();
    }

    @Test
    void rejectsTwoSwappedDigits() {
        assertThat(Luhn.isValid("21344")).isFalse();
    }
}
