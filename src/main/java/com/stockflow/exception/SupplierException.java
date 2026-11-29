package com.stockflow.exception;

public class SupplierException extends RuntimeException {
    private final int status;
    public SupplierException(int status, String message) {
        super(message);
        this.status = status;
    }
    public int getStatus() { return status; }
}
