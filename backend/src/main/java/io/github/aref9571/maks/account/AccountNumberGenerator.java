package io.github.aref9571.maks.account;

import java.util.function.Predicate;
import java.util.random.RandomGenerator;

public class AccountNumberGenerator {

    private static final String PREFIX = "WA";
    private static final int RANDOM_DIGITS = 9;
    private static final int MAX_ATTEMPTS = 5;

    private final RandomGenerator random;

    public AccountNumberGenerator(RandomGenerator random) {
        this.random = random;
    }

    public String generate(Predicate<String> isTaken) {
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            String number = nextNumber();
            if (!isTaken.test(number)) {
                return number;
            }
        }
        throw new IllegalStateException(
                "No free account number after " + MAX_ATTEMPTS + " attempts");
    }

    private String nextNumber() {
        StringBuilder digits = new StringBuilder(RANDOM_DIGITS);
        for (int i = 0; i < RANDOM_DIGITS; i++) {
            digits.append(random.nextInt(10));
        }
        return PREFIX + digits + Luhn.checkDigit(digits.toString());
    }
}
