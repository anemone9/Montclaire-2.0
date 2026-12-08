package com.comp4348.store.postdispatch.domain;

// Owner: Member C. Mirrors common.events.DeliveryStatusEvent.Stage plus LOST.
public enum DeliveryStatus {
    REQUEST_RECEIVED,
    PICKED_UP,
    IN_TRANSIT,
    DELIVERED,
    LOST
}
