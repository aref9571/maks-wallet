package io.github.aref9571.maks.auth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class EmailMaskerTest {

    @Test
    void keepsTheFirstLetterAndTheDomain() {
        assertThat(EmailMasker.maskEmail("anna@example.com")).isEqualTo("a***@example.com");
    }

    @Test
    void masksAOneLetterLocalPartTheSameWay() {
        assertThat(EmailMasker.maskEmail("a@example.com")).isEqualTo("a***@example.com");
    }

    @Test
    void returnsStarsWhenThereIsNoAtSign() {
        assertThat(EmailMasker.maskEmail("not-an-email")).isEqualTo("***");
    }

    @Test
    void returnsStarsForNull() {
        assertThat(EmailMasker.maskEmail(null)).isEqualTo("***");
    }

    @Test
    void neverLetsALineBreakIntoTheLog() {
        assertThat(EmailMasker.maskEmail("a@example.com\nINFO fake line")).doesNotContain("\n");
        assertThat(EmailMasker.maskEmail("\nx@example.com")).doesNotContain("\n");
    }
}
