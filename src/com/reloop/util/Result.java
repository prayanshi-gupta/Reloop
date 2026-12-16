package com.reloop.util;

/**
 * A simple reusable generic result wrapper.
 *
 * <p>Used by services and handlers to return an operation outcome without
 * throwing exceptions for expected business results.
 *
 * @param <T> the type of the returned data (may be {@code null} when there is
 *            no payload, e.g. for a plain success/failure operation)
 */
public class Result<T> {

    private final boolean success;
    private final String message;
    private final T data;

    private Result(boolean success, String message, T data) {
        this.success = success;
        this.message = message;
        this.data = data;
    }

    public boolean isSuccess() {
        return success;
    }

    public String getMessage() {
        return message;
    }

    public T getData() {
        return data;
    }

    /**
     * Creates a successful result carrying data.
     */
    public static <T> Result<T> success(String message, T data) {
        return new Result<>(true, message, data);
    }

    /**
     * Creates a successful result with no payload.
     */
    public static <T> Result<T> success(String message) {
        return new Result<>(true, message, null);
    }

    /**
     * Creates a failed result carrying an error message.
     */
    public static <T> Result<T> error(String message) {
        return new Result<>(false, message, null);
    }

    @Override
    public String toString() {
        return "Result{success=" + success + ", message='" + message + "', data=" + data + "}";
    }
}
