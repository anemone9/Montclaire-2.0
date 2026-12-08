package com.comp4348.store.orderinitiation.repository;

import com.comp4348.store.orderinitiation.domain.WarehouseStock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.List;

public interface WarehouseStockRepository extends JpaRepository<WarehouseStock, Long> {

    List<WarehouseStock> findByProductId(Long productId);

    interface StockTotal {
        Long getProductId();
        long getAvailable();
    }

    @Query("select s.product.id as productId, sum(s.quantityOnHand - s.quantityReserved) as available " +
           "from WarehouseStock s group by s.product.id")
    List<StockTotal> availableByProduct();

    @Query("select coalesce(sum(s.quantityOnHand - s.quantityReserved),0) from WarehouseStock s where s.product.id = :id")
    long availableFor(@Param("id") long id);

    // Every writer locks rows in this order to avoid inter-warehouse deadlocks.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from WarehouseStock s where s.product.id = :productId order by s.id")
    List<WarehouseStock> findByProductIdForUpdate(@Param("productId") Long productId);
}
