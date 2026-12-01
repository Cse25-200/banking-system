package com.bank.dao;

/** Thrown when a database operation fails (wraps the checked SQLException). */
public class DataAccessException extends RuntimeException {
    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}