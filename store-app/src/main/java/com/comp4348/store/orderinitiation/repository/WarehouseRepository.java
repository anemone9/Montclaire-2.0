package com.comp4348.store.orderinitiation.repository;

import com.comp4348.store.orderinitiation.domain.Warehouse;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WarehouseRepository extends JpaRepository<Warehouse, Long> {
}
