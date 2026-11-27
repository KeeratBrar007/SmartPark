package com.personal.smartpark.DTO;

/** Shared regular expressions for request validation. */
public final class ValidationPatterns {

    /** 4-15 letters/digits once spaces and dashes are removed, e.g. "PB 11 AB 1234" or "PB11-AB-1234". */
    public static final String PLATE = "^(?=(?:[ -]*[A-Za-z0-9]){4,15}[ -]*$)[A-Za-z0-9 -]+$";
    public static final String PLATE_MESSAGE = "Plate number must have 4-15 letters or digits (spaces and dashes allowed)";
    public static final String PHONE = "^\\+?[0-9]{7,15}$";
    public static final String PHONE_MESSAGE = "Phone must be 7-15 digits, optionally starting with +";

    private ValidationPatterns() {
    }
}
