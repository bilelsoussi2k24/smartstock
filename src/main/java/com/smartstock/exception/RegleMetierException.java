package com.smartstock.exception;

/** Regle metier non respectee (stock insuffisant, doublon, suppression interdite...). */
public class RegleMetierException extends RuntimeException {

    public RegleMetierException(String message) {
        super(message);
    }
}
