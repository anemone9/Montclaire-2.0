package com.comp4348.store.orderinitiation.domain;

import com.comp4348.store.auth.AppUser;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

// Owner: Member A (created here), then read/updated by B and C as it moves
// through OrderStatus.
@Entity
@Table(name = "orders")
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "customer_id")
    private AppUser customer;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private OrderStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StockStatus stockStatus = StockStatus.NONE;

    @Version
    private long version;

    @Column(nullable = false)
    private BigDecimal totalAmount;

    @Column(nullable = false)
    private Instant createdAt;

    @Column(length = 500)
    private String deliveryAddress;

    @Column(length = 100)
    private String customerBankAccountId;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<OrderItem> items = new ArrayList<>();

    protected Order() {
    }

    public Order(AppUser customer, BigDecimal totalAmount) {
        if (customer == null || totalAmount == null || totalAmount.signum() < 0) {
            throw new IllegalArgumentException("Customer and non-negative total amount are required");
        }
        this.customer = customer;
        this.totalAmount = totalAmount;
        this.status = OrderStatus.PLACED;
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public void setCheckoutDetails(String address, String bankAccountId) {
        if (status != OrderStatus.PLACED) throw new IllegalStateException("Checkout details are immutable after reservation");
        if (address == null || address.isBlank() || address.length() > 500
                || bankAccountId == null || bankAccountId.isBlank() || bankAccountId.length() > 100) {
            throw new IllegalArgumentException("Delivery address and bank account are required");
        }
        deliveryAddress = address.strip();
        customerBankAccountId = bankAccountId;
    }

    public String getDeliveryAddress() { return deliveryAddress; }
    public String getCustomerBankAccountId() { return customerBankAccountId; }

    public AppUser getCustomer() {
        return customer;
    }

    public OrderStatus getStatus() {
        return status;
    }

    public void setStatus(OrderStatus status) {
        transitionTo(status);
    }

    public boolean transitionTo(OrderStatus next) {
        if (!status.canTransitionTo(next)) {
            throw new IllegalStateException("Invalid order transition: " + status + " -> " + next);
        }
        if (status == next) return false;
        if (next == OrderStatus.STOCK_RESERVED && stockStatus != StockStatus.RESERVED
                || next == OrderStatus.DISPATCHED && stockStatus != StockStatus.FINALISED
                || next == OrderStatus.CANCELLED && (stockStatus == StockStatus.RESERVED || stockStatus == StockStatus.FINALISED)) {
            throw new IllegalStateException("Stock must be updated in the same transaction before changing order status");
        }
        this.status = next;
        return true;
    }

    public StockStatus getStockStatus() { return stockStatus; }

    public void markStockReserved() {
        if (status != OrderStatus.PLACED || items.isEmpty()) throw new IllegalStateException("Order needs allocations before reservation");
        changeStockStatus(StockStatus.NONE, StockStatus.RESERVED);
        transitionTo(OrderStatus.STOCK_RESERVED);
    }

    public void markStockFinalised() {
        if (status != OrderStatus.DISPATCHING) throw new IllegalStateException("Delivery must be in progress before finalisation");
        changeStockStatus(StockStatus.RESERVED, StockStatus.FINALISED);
    }

    public void markStockReleased() { changeStockStatus(StockStatus.RESERVED, StockStatus.RELEASED); }

    public void markStockRestored() { changeStockStatus(StockStatus.FINALISED, StockStatus.RESTORED); }

    private void changeStockStatus(StockStatus expected, StockStatus next) {
        if (stockStatus != expected) throw new IllegalStateException("Invalid stock transition: " + stockStatus + " -> " + next);
        stockStatus = next;
    }

    public void addItem(Product product, Warehouse warehouse, int quantity) {
        if (status != OrderStatus.PLACED) throw new IllegalStateException("Allocations cannot change after reservation");
        if (product == null || warehouse == null || quantity <= 0) throw new IllegalArgumentException("Valid allocation is required");
        if (!items.isEmpty() && items.get(0).getProduct() != product
                && (product.getId() == null || !product.getId().equals(items.get(0).getProduct().getId()))) {
            throw new IllegalArgumentException("Only one product type is allowed per order");
        }
        items.add(new OrderItem(this, product, warehouse, quantity));
    }

    public BigDecimal getTotalAmount() {
        return totalAmount;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public List<OrderItem> getItems() {
        return java.util.Collections.unmodifiableList(items);
    }
}
