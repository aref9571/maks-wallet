package io.github.aref9571.maks.account;

public final class Luhn {

    private Luhn() {}

    public static int checkDigit(String digits) {
        int sum = 0;
        boolean doubleIt = true;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int num = digits.charAt(i) - '0';
            if (doubleIt) {
                num = num * 2;
                if (num > 9) {
                    num = num - 9;
                }
            }
            sum += num;
            doubleIt = !doubleIt;
        }
        return (10 - sum % 10) % 10;
    }

    public static boolean isValid(String number) {
        String payload = number.substring(0, number.length() - 1);
        int lastDigit = number.charAt(number.length() - 1) - '0';
        return checkDigit(payload) == lastDigit;
    }
}
