package com.vaultvision.util;

import java.math.BigDecimal;
import java.util.regex.Pattern;

/**
 * Input validation and normalisation. Each check returns null when the value is valid,
 * or a message that tells the user exactly what to fix.
 */
public final class Validator {

    public static final int NAME_MAX = 60;
    public static final int ADDRESS_MIN = 5;
    public static final int ADDRESS_MAX = 200;
    public static final int EMAIL_MAX = 100;

    private static final Pattern NAME = Pattern.compile("^[A-Za-z][A-Za-z .'-]*[A-Za-z.]$");
    private static final Pattern PHONE = Pattern.compile("^[6-9]\\d{9}$");              // Indian mobile number
    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}$");
    private static final Pattern AADHAAR = Pattern.compile("^[2-9]\\d{11}$");           // never starts with 0 or 1
    private static final Pattern PIN = Pattern.compile("^\\d{4}$");
    private static final Pattern ACCOUNT_NUMBER = Pattern.compile("^\\d{1,12}$");
    private static final Pattern AMOUNT = Pattern.compile("^\\d{1,13}(\\.\\d{1,2})?$");
    private static final Pattern ADDRESS_CHARS = Pattern.compile("^[\\p{L}\\p{N} ,./#()&'-]+$");

    private Validator() {
    }

    // ---------- normalisation (applied before validating and saving) ----------

    /** Trims and collapses repeated spaces. */
    public static String clean(String s) {
        return s == null ? "" : s.trim().replaceAll("\\s+", " ");
    }

    public static String normalizeEmail(String s) {
        return clean(s).toLowerCase();
    }

    /** Allows the user to type "1234 5678 9012"; stores digits only. */
    public static String normalizeAadhaar(String s) {
        return s == null ? "" : s.replaceAll("[\\s-]", "");
    }

    public static String normalizePhone(String s) {
        String digits = s == null ? "" : s.replaceAll("[\\s-]", "");
        if (digits.startsWith("+91")) digits = digits.substring(3);
        return digits;
    }

    // ---------- field checks ----------

    public static String checkName(String name) {
        if (name.isEmpty()) return "Name is required.";
        if (name.length() < 2) return "Name must be at least 2 characters.";
        if (name.length() > NAME_MAX) return "Name can be at most " + NAME_MAX + " characters.";
        if (!NAME.matcher(name).matches()) return "Name can only contain letters, spaces, dots, apostrophes and hyphens.";
        return null;
    }

    public static String checkAddress(String address) {
        if (address.isEmpty()) return "Address is required.";
        if (address.length() < ADDRESS_MIN) return "Address is too short.";
        if (address.length() > ADDRESS_MAX) return "Address can be at most " + ADDRESS_MAX + " characters.";
        if (!ADDRESS_CHARS.matcher(address).matches()) return "Address contains characters that aren't allowed.";
        return null;
    }

    public static String checkPhone(String phone) {
        if (phone.isEmpty()) return "Phone number is required.";
        if (!phone.chars().allMatch(Character::isDigit)) return "Phone number can only contain digits.";
        if (phone.length() != 10) return "Phone number must be exactly 10 digits (you entered " + phone.length() + ").";
        if (!PHONE.matcher(phone).matches()) return "Phone number must start with 6, 7, 8 or 9.";
        return null;
    }

    public static String checkEmail(String email) {
        if (email.isEmpty()) return "Email is required.";
        if (email.length() > EMAIL_MAX) return "Email can be at most " + EMAIL_MAX + " characters.";
        if (!email.contains("@")) return "Email must contain an @ (for example name@gmail.com).";
        if (!EMAIL.matcher(email).matches()) return "Email is not valid (for example name@gmail.com).";
        return null;
    }

    public static String checkAadhaar(String aadhaar) {
        if (aadhaar.isEmpty()) return "Aadhaar number is required.";
        if (!aadhaar.chars().allMatch(Character::isDigit)) return "Aadhaar number can only contain digits.";
        if (aadhaar.length() != 12) return "Aadhaar number must be exactly 12 digits (you entered " + aadhaar.length() + ").";
        if (!AADHAAR.matcher(aadhaar).matches()) return "Aadhaar number cannot start with 0 or 1.";
        return null;
    }

    /** Checks a new PIN: 4 digits, not trivially guessable, and matching the confirmation. */
    public static String checkNewPin(char[] pin, char[] confirm) {
        String p = new String(pin);
        if (p.isEmpty()) return "PIN is required.";
        if (!PIN.matcher(p).matches()) return "PIN must be exactly 4 digits.";
        if (isWeakPin(p)) return "PIN is too easy to guess (avoid 1111, 1234, 4321 and similar).";
        if (!p.equals(new String(confirm))) return "PIN and Confirm PIN do not match.";
        return null;
    }

    public static boolean isPinFormat(char[] pin) {
        return PIN.matcher(new String(pin)).matches();
    }

    private static boolean isWeakPin(String p) {
        boolean allSame = p.chars().distinct().count() == 1;
        boolean ascending = true;
        boolean descending = true;
        for (int i = 1; i < p.length(); i++) {
            int diff = p.charAt(i) - p.charAt(i - 1);
            if (diff != 1) ascending = false;
            if (diff != -1) descending = false;
        }
        return allSame || ascending || descending;
    }

    /** Parses an account number, or returns -1 if it isn't one. */
    public static long parseAccountNumber(String s) {
        String v = clean(s);
        if (!ACCOUNT_NUMBER.matcher(v).matches()) return -1;
        return Long.parseLong(v);
    }

    /** Parses an amount like "5000", "5,000" or "5000.50"; returns null if the format is wrong. */
    public static BigDecimal parseAmount(String s) {
        String v = clean(s).replace(",", "").replace(" ", "");
        if (v.startsWith("Rs.")) v = v.substring(3);
        if (v.startsWith("₹")) v = v.substring(1);
        if (!AMOUNT.matcher(v).matches()) return null;
        return new BigDecimal(v);
    }
}
