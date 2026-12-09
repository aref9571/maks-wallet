package io.github.aref9571.maks.auth;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TokenHasherTest {

    @Test
    void hashesAbcToTheKnownSha256Value() {
        String hash = TokenHasher.sha256Hex("abc");

        assertThat(hash)
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

    @Test
    void givesTheSameHashForTheSameInputAndExactly64Characters() {
        String first = TokenHasher.sha256Hex("some-refresh-token");
        String second = TokenHasher.sha256Hex("some-refresh-token");

        assertThat(first).isEqualTo(second).hasSize(64);
    }
}
