package com.personal.smartpark.model;

/** WAITING -> ADMITTED (got a slot) or CANCELLED (left / removed by the gate keeper). */
public enum QueueStatus {
    WAITING,
    ADMITTED,
    CANCELLED
}
