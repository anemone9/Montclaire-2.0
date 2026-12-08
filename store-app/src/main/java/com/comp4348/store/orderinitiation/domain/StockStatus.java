package com.comp4348.store.orderinitiation.domain;

/** Persisted per-order guard against applying a stock operation more than once. */
public enum StockStatus {
    NONE, RESERVED, FINALISED, RELEASED, RESTORED
}
