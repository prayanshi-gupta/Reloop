package com.reloop.util;

import java.util.ArrayList;
import java.util.List;

/**
 * Beginner-friendly string parsing and character validation helpers.
 * Uses only basic String loops and Character checks (NO regular expressions).
 */
public class StringParseUtil {

    private StringParseUtil() {
    }

    /**
     * Splits text on a single character delimiter without using String.split() regex.
     */
    public static List<String> splitByChar(String text, char delimiter) {
        List<String> parts = new ArrayList<>();
        if (text == null) {
            return parts;
        }
        int start = 0;
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == delimiter) {
                parts.add(text.substring(start, i));
                start = i + 1;
            }
        }
        parts.add(text.substring(start));
        return parts;
    }

    /**
     * Reads a query parameter value from a URL query string without regex split.
     */
    public static String getQueryParam(String query, String paramName) {
        if (query == null || query.isEmpty() || paramName == null || paramName.isEmpty()) {
            return null;
        }
        List<String> pairs = splitByChar(query, '&');
        for (String pair : pairs) {
            int eqIndex = pair.indexOf('=');
            if (eqIndex > 0) {
                String key = pair.substring(0, eqIndex);
                if (paramName.equals(key)) {
                    return pair.substring(eqIndex + 1);
                }
            }
        }
        return null;
    }

    /**
     * Reads an integer query parameter or returns defaultValue if missing/invalid.
     */
    public static int getIntQueryParam(String query, String paramName, int defaultValue) {
        String raw = getQueryParam(query, paramName);
        if (raw == null || raw.trim().isEmpty()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    /**
     * Validates an email address using plain Java character checks (zero regex).
     */
    public static boolean isValidEmail(String email) {
        if (email == null) {
            return false;
        }
        String trimmed = email.trim();
        if (trimmed.length() < 5 || trimmed.length() > 120) {
            return false;
        }
        if (trimmed.contains(" ")) {
            return false;
        }

        int atIndex = trimmed.indexOf('@');
        int lastAtIndex = trimmed.lastIndexOf('@');
        if (atIndex <= 0 || atIndex != lastAtIndex) {
            return false;
        }

        String localPart = trimmed.substring(0, atIndex);
        String domainPart = trimmed.substring(atIndex + 1);
        if (localPart.isEmpty() || domainPart.length() < 3) {
            return false;
        }

        // Check local part characters
        for (int i = 0; i < localPart.length(); i++) {
            char ch = localPart.charAt(i);
            boolean allowed = Character.isLetterOrDigit(ch) || ch == '.' || ch == '_' || ch == '-' || ch == '+';
            if (!allowed) {
                return false;
            }
        }

        // Domain must contain at least one dot, not at start or end
        int dotIndex = domainPart.lastIndexOf('.');
        if (dotIndex <= 0 || dotIndex >= domainPart.length() - 2) {
            return false;
        }
        if (domainPart.contains("..")) {
            return false;
        }

        for (int i = 0; i < domainPart.length(); i++) {
            char ch = domainPart.charAt(i);
            boolean allowed = Character.isLetterOrDigit(ch) || ch == '.' || ch == '-';
            if (!allowed) {
                return false;
            }
        }

        // Top-level domain (after last dot) must be letters only (at least 2 chars)
        String tld = domainPart.substring(dotIndex + 1);
        if (tld.length() < 2) {
            return false;
        }
        for (int i = 0; i < tld.length(); i++) {
            if (!Character.isLetter(tld.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    /**
     * Validates a phone number using plain character checks (7 to 15 digits).
     */
    public static boolean isValidPhone(String phone) {
        if (phone == null || phone.trim().isEmpty()) {
            return true; // optional when blank
        }
        String trimmed = phone.trim();
        int digitCount = 0;
        for (int i = 0; i < trimmed.length(); i++) {
            char ch = trimmed.charAt(i);
            if (Character.isDigit(ch)) {
                digitCount++;
            } else if (ch == '+' && i == 0) {
                // Leading + is allowed
            } else if (ch == ' ' || ch == '-') {
                // Separator spaces and hyphens allowed
            } else {
                return false;
            }
        }
        return digitCount >= 7 && digitCount <= 15;
    }
}
