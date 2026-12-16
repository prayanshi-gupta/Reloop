package com.reloop.util;

import com.reloop.exception.ValidationException;

/**
 * Validates and sanitizes user input (emails, passwords, phones, quantities, names).
 * Strictly uses plain Java string and Character checks (NO regular expressions).
 */
public class InputValidator {

    public static void validateRegistration(String name, String email, String password, String role) throws ValidationException {
        validateName(name, "Name");
        validateEmail(email);
        validatePassword(password);
        if (role == null || role.trim().isEmpty()) {
            throw new ValidationException("Role is required");
        }
    }

    public static void validateName(String name, String fieldLabel) throws ValidationException {
        if (name == null || name.trim().isEmpty()) {
            throw new ValidationException(fieldLabel + " is required");
        }
        String trimmed = name.trim();
        if (trimmed.length() < 2 || trimmed.length() > 100) {
            throw new ValidationException(fieldLabel + " must be between 2 and 100 characters");
        }
    }

    public static void validateEmail(String email) throws ValidationException {
        if (email == null || email.trim().isEmpty()) {
            throw new ValidationException("Email is required");
        }
        if (!StringParseUtil.isValidEmail(email)) {
            throw new ValidationException("Invalid email format: " + email);
        }
    }

    public static void validatePassword(String password) throws ValidationException {
        if (password == null || password.length() < 6) {
            throw new ValidationException("Password must be at least 6 characters long");
        }
    }

    public static void validatePhone(String phone) throws ValidationException {
        if (!StringParseUtil.isValidPhone(phone)) {
            throw new ValidationException("Phone number must contain 7 to 15 digits (optional +, spaces, or -)");
        }
    }

    public static void validatePositiveQuantity(double quantity, String materialName) throws ValidationException {
        if (Double.isNaN(quantity) || Double.isInfinite(quantity) || quantity <= 0) {
            throw new ValidationException("Quantity for " + materialName + " must be strictly greater than 0");
        }
        if (quantity > 10000) {
            throw new ValidationException("Quantity for " + materialName + " exceeds maximum reasonable limit (10,000)");
        }
    }

    public static String sanitize(String input) {
        if (input == null) return "";
        return input.trim().replace("<", "&lt;").replace(">", "&gt;");
    }
}
