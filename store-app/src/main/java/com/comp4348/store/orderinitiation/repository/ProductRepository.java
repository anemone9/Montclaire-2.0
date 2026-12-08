package com.comp4348.store.orderinitiation.repository;

import com.comp4348.store.orderinitiation.domain.Product;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, Long> {
}
