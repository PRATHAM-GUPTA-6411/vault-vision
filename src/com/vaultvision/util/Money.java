package com.vaultvision.util;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Formats amounts in the Indian style: Rs. 1,23,45,678.90 */
public final class Money {

    private Money() {
    }

    public static String format(BigDecimal amount) {
        BigDecimal value = amount.setScale(2, RoundingMode.HALF_UP);
        boolean negative = value.signum() < 0;
        String plain = value.abs().toPlainString();
        String rupees = plain.substring(0, plain.indexOf('.'));
        String paise = plain.substring(plain.indexOf('.') + 1);

        StringBuilder grouped = new StringBuilder();
        int len = rupees.length();
        if (len <= 3) {
            grouped.append(rupees);
        } else {
            String head = rupees.substring(0, len - 3);
            String last3 = rupees.substring(len - 3);
            for (int i = 0; i < head.length(); i++) {
                if (i > 0 && (head.length() - i) % 2 == 0) grouped.append(',');
                grouped.append(head.charAt(i));
            }
            grouped.append(',').append(last3);
        }
        return (negative ? "-" : "") + "Rs. " + grouped + "." + paise;
    }
}
