package com.comp4348.store.orderinitiation.domain;

import jakarta.persistence.*;

import java.math.BigDecimal;

// Owner: Member A
@Entity
@Table(name = "product")
public class Product {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private BigDecimal price;

    protected Product() {
    }

    public Product(String name, BigDecimal price) {
        this.name = name;
        this.price = price;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void changePrice(BigDecimal price) { this.price = price; }

    public BigDecimal getPrice() {
        return price;
    }
}
