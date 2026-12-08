package com.comp4348.store.orderinitiation.domain;

import jakarta.persistence.*;

/**
 * Tracks per-warehouse, per-product stock through the reserve -> finalise ->
 * (restore on cancel) lifecycle:
 *   - quantityOnHand: book stock, deducted once payment and pickup arrangement are confirmed
 *   - quantityReserved: held for orders not yet finalised or cancelled
 * Member A owns these rules; workflow services supply transaction/locking/idempotency.
 */
@Entity
@Table(name = "warehouse_stock")
public class WarehouseStock {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "warehouse_id")
    private Warehouse warehouse;

    @ManyToOne(optional = false)
    @JoinColumn(name = "product_id")
    private Product product;

    @Column(nullable = false)
    private int quantityOnHand;

    @Column(nullable = false)
    private int quantityReserved;

    @Version
    private long version;

    protected WarehouseStock() {
    }

    public WarehouseStock(Warehouse warehouse, Product product, int quantityOnHand) {
        if (warehouse == null || product == null || quantityOnHand < 0) {
            throw new IllegalArgumentException("Warehouse, product and non-negative stock are required");
        }
        this.warehouse = warehouse;
        this.product = product;
        this.quantityOnHand = quantityOnHand;
        this.quantityReserved = 0;
    }

    public int availableToReserve() {
        return quantityOnHand - quantityReserved;
    }

    public void reserve(int quantity) {
        requirePositive(quantity);
        if (quantity > availableToReserve()) throw new IllegalStateException("Insufficient available stock");
        quantityReserved += quantity;
    }

    public void finalise(int quantity) {
        requireReserved(quantity);
        quantityOnHand -= quantity;
        quantityReserved -= quantity;
    }

    public void release(int quantity) {
        requireReserved(quantity);
        quantityReserved -= quantity;
    }

    /** Restore a previously finalised deduction, never an unfinalised reservation. */
    public void restore(int quantity) {
        requirePositive(quantity);
        quantityOnHand = Math.addExact(quantityOnHand, quantity);
    }

    private void requireReserved(int quantity) {
        requirePositive(quantity);
        if (quantity > quantityReserved) throw new IllegalStateException("Quantity exceeds reserved stock");
    }

    private static void requirePositive(int quantity) {
        if (quantity <= 0) throw new IllegalArgumentException("Quantity must be positive");
    }

    public Long getId() {
        return id;
    }

    public Warehouse getWarehouse() {
        return warehouse;
    }

    public Product getProduct() {
        return product;
    }

    public int getQuantityOnHand() {
        return quantityOnHand;
    }

    public int getQuantityReserved() {
        return quantityReserved;
    }
}
