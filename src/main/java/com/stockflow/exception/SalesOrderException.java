package com.stockflow.exception;

public class SalesOrderException extends RuntimeException {
    private final int status;
    public SalesOrderException(int status, String message) {
        super(message);
        this.status = status;
    }
    public int getStatus() { return status; }
}
