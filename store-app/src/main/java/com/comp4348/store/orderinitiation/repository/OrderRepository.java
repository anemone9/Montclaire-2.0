package com.comp4348.store.orderinitiation.repository;

import com.comp4348.store.orderinitiation.domain.Order;
import com.comp4348.store.orderinitiation.domain.OrderStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface OrderRepository extends JpaRepository<Order, Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.id = :id")
    Optional<Order> findByIdForUpdate(@Param("id") Long id);

    Optional<Order> findByIdAndCustomerId(Long id, Long customerId);
    Page<Order> findByCustomerIdOrderByCreatedAtDescIdDesc(Long customerId, Pageable pageable);

    @Query("select o.id from Order o where o.status=com.comp4348.store.orderinitiation.domain.OrderStatus.STOCK_RESERVED and not exists (select t.orderId from ProcessingTask t where t.orderId=o.id) order by o.id")
    java.util.List<Long> findUnscheduledReserved(Pageable page);

    // Durable handoff for B: reserved orders survive broker outages and process restarts.
    Page<Order> findByStatusOrderByIdAsc(OrderStatus status, Pageable pageable);
}
