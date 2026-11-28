package com.example.gymmanagement.core;

/** A repository callback returns either data or a user-facing error. Never expose credentials. */
public final class Result<T> {
    public final T data;
    public final String error;
    private Result(T data, String error) { this.data = data; this.error = error; }
    public boolean isSuccess() { return error == null; }
    public static <T> Result<T> success(T data) { return new Result<>(data, null); }
    public static <T> Result<T> failure(String error) { return new Result<>(null, error); }
    public interface Callback<T> { void onResult(Result<T> result); }
}
