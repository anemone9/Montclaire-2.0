package com.comp4348.store.common.logging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * NFR: "Log critical events with timestamps, particularly component
 * communication and integration events." Use this (or your own SLF4J
 * logger, just keep the format consistent) at every call in/out of Bank,
 * DeliveryCo, EmailService and every RabbitMQ publish/consume. SLF4J's
 * default pattern already includes a timestamp; configure it explicitly
 * in application.yml if you want a specific format for the report.
 */
public final class IntegrationLog {

    private static final Logger log = LoggerFactory.getLogger("INTEGRATION");

    private IntegrationLog() {
    }

    public static void outbound(String component, String action, Object payload) {
        log.info("OUT -> {} : {} : {}", component, action, payload);
    }

    public static void inbound(String component, String action, Object payload) {
        log.info("IN <- {} : {} : {}", component, action, payload);
    }

    public static void failure(String component, String action, Throwable ex) {
        log.error("FAIL {} : {}", component, action, ex);
    }
}
