package com.stockflow.exception;

public class PurchaseOrderException extends RuntimeException {
    private final int status;
    public PurchaseOrderException(int status, String message) {
        super(message);
        this.status = status;
    }
    public int getStatus() { return status; }
}
