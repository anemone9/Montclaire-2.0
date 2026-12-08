package com.comp4348.store.orderinitiation.domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

// Example unit test -- add real ones per module as you implement it.
// Full @SpringBootTest context tests need either a Postgres testcontainer
// or an H2-Postgres-compatible profile, since V1__init_schema.sql uses
// Postgres-specific types (BIGSERIAL, TIMESTAMPTZ). Left for the group to
// set up (e.g. Testcontainers) rather than assumed here.
class WarehouseStockTest {

    @Test
    void availableToReserve_isOnHandMinusReserved() {
        Warehouse warehouse = new Warehouse("Sydney Warehouse", "1 Broadway");
        Product product = new Product("Widget", java.math.BigDecimal.valueOf(19.99));
        WarehouseStock stock = new WarehouseStock(warehouse, product, 10);

        assertEquals(10, stock.availableToReserve());
    }
}
