package io.github.aref9571.maks.auth;

public final class EmailMasker {

    private static final String MASKED = "***";
    private static final String PLAIN_DOMAIN = "[A-Za-z0-9.-]+";

    private EmailMasker() {}

    public static String maskEmail(String email) {
        if (email == null) {
            return MASKED;
        }
        int atIndex = email.indexOf('@');
        if (atIndex < 1) {
            return MASKED;
        }
        String domain = email.substring(atIndex + 1);
        if (!domain.matches(PLAIN_DOMAIN)) {
            return MASKED;
        }
        char first = email.charAt(0);
        char visibleFirst = Character.isLetterOrDigit(first) ? first : '*';
        return visibleFirst + MASKED + "@" + domain;
    }
}
