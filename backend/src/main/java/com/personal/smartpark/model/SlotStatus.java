package com.personal.smartpark.model;

/** OCCUPIED is only ever set by the entry/exit workflow, never directly by a client. */
public enum SlotStatus {
    AVAILABLE,
    OCCUPIED,
    OUT_OF_SERVICE
}
