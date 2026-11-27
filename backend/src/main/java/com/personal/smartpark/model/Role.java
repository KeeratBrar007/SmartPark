package com.personal.smartpark.model;

/** Authoritative role granted by the server. Never taken from a client payload or token claim. */
public enum Role {
    CUSTOMER,
    OPERATOR,
    ADMIN
}
