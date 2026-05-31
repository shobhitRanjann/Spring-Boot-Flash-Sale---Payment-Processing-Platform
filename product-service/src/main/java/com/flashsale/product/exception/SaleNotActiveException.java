package com.flashsale.product.exception;

public class SaleNotActiveException extends RuntimeException {
    public SaleNotActiveException(String message) {
        super(message);
    }
}
