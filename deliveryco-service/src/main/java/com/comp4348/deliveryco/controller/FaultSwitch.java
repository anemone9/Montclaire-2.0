package com.comp4348.deliveryco.controller;

import java.util.concurrent.atomic.AtomicReference;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Demo configuration only; financial and delivery state remain database-backed. */
public class FaultSwitch {
    public enum Mode { NORMAL, UNAVAILABLE, LOSE_RESPONSE_ONCE }
    private final AtomicReference<Mode> mode = new AtomicReference<>(Mode.NORMAL);
    public Mode get() { return mode.get(); }
    public void set(Mode value) { mode.set(value); }
    public void beforeRequest() {
        if (get() == Mode.UNAVAILABLE) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Simulated service outage");
    }
    public void afterCommit() {
        if (mode.compareAndSet(Mode.LOSE_RESPONSE_ONCE, Mode.NORMAL)) {
            throw new ResponseStatusException(HttpStatus.GATEWAY_TIMEOUT, "Simulated lost response AFTER committed operation");
        }
    }
}
