package com.comp4348.store.postdispatch.domain;

import com.comp4348.store.orderinitiation.domain.Order;
import jakarta.persistence.*;

import java.time.Instant;

// Owner: Member C
@Entity
@Table(name = "delivery")
public class Delivery {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false)
    @JoinColumn(name = "order_id")
    private Order order;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private DeliveryStatus status;

    @Column(nullable = false)
    private Instant updatedAt;

    protected Delivery() {
    }

    public Delivery(Order order) {
        this.order = order;
        this.status = DeliveryStatus.REQUEST_RECEIVED;
        this.updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Order getOrder() {
        return order;
    }

    public DeliveryStatus getStatus() {
        return status;
    }

    public void setStatus(DeliveryStatus status) {
        this.status = status;
        this.updatedAt = Instant.now();
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
