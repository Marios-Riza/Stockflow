package com.stockflow.exception;

public class CustomerException extends RuntimeException {
    private final int status;
    public CustomerException(int status, String message) {
        super(message);
        this.status = status;
    }
    public int getStatus() { return status; }
}
