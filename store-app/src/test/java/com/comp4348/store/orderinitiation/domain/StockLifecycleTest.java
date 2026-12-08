package com.comp4348.store.orderinitiation.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

class StockLifecycleTest {
    private WarehouseStock stock(int quantity) {
        return new WarehouseStock(new Warehouse("Sydney", "Broadway"), new Product("Widget", BigDecimal.TEN), quantity);
    }

    @Test void reserveThenReleaseDoesNotCreateStock() {
        WarehouseStock stock = stock(10);
        stock.reserve(6);
        assertEquals(4, stock.availableToReserve());
        assertEquals(10, stock.getQuantityOnHand());
        stock.release(6);
        assertEquals(10, stock.availableToReserve());
        assertEquals(0, stock.getQuantityReserved());
    }

    @Test void finaliseThenRestoreReversesExactlyOneDeduction() {
        WarehouseStock stock = stock(10);
        stock.reserve(6);
        stock.finalise(6);
        assertEquals(4, stock.getQuantityOnHand());
        assertEquals(0, stock.getQuantityReserved());
        stock.restore(6);
        assertEquals(10, stock.getQuantityOnHand());
    }

    @Test void cannotConsumeOtherAvailableStockAsAReservation() {
        WarehouseStock stock = stock(10);
        stock.reserve(4);
        assertThrows(IllegalStateException.class, () -> stock.reserve(7));
        assertThrows(IllegalStateException.class, () -> stock.finalise(5));
        assertThrows(IllegalStateException.class, () -> stock.release(5));
        assertEquals(10, stock.getQuantityOnHand());
        assertEquals(4, stock.getQuantityReserved());
    }

    @ParameterizedTest @ValueSource(ints = {0, -1, Integer.MIN_VALUE})
    void rejectsNonPositiveOperations(int quantity) {
        WarehouseStock stock = stock(10);
        assertThrows(IllegalArgumentException.class, () -> stock.reserve(quantity));
        assertThrows(IllegalArgumentException.class, () -> stock.finalise(quantity));
        assertThrows(IllegalArgumentException.class, () -> stock.release(quantity));
        assertThrows(IllegalArgumentException.class, () -> stock.restore(quantity));
    }

    @Test void rejectsNegativeInitialStockAndOverflow() {
        assertThrows(IllegalArgumentException.class, () -> stock(-1));
        WarehouseStock stock = stock(Integer.MAX_VALUE);
        assertThrows(ArithmeticException.class, () -> stock.restore(1));
        assertEquals(Integer.MAX_VALUE, stock.getQuantityOnHand());
    }
}
