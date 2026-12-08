package com.comp4348.store.orderinitiation.service;

import com.comp4348.store.orderinitiation.domain.WarehouseStock;
import com.comp4348.store.orderinitiation.repository.WarehouseStockRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Owner: Member A.
 * Finds warehouse(s) that together can fulfil a requested quantity of a
 * single product. Spec: any combination of warehouses is fine, no need to
 * minimise the number used.
 */
@Service
public class WarehouseMatchingService {

    private final WarehouseStockRepository warehouseStockRepository;

    public WarehouseMatchingService(WarehouseStockRepository warehouseStockRepository) {
        this.warehouseStockRepository = warehouseStockRepository;
    }

    public record Allocation(Long warehouseId, int quantity) {
    }

    /** Caller must keep the transaction open until the allocation has been reserved. */
    @Transactional(propagation = Propagation.MANDATORY)
    public List<Allocation> findAllocation(Long productId, int requestedQuantity) {
        return allocate(warehouseStockRepository.findByProductIdForUpdate(productId), requestedQuantity);
    }

    public List<Allocation> allocate(List<WarehouseStock> stocks, int requestedQuantity) {
        if (requestedQuantity <= 0) throw new IllegalArgumentException("Quantity must be positive");
        List<WarehouseStock> sorted = stocks.stream()
                .sorted(Comparator.comparing(s -> s.getWarehouse().getId())).toList();
        for (WarehouseStock stock : sorted) {
            if (stock.availableToReserve() >= requestedQuantity) {
                return List.of(new Allocation(stock.getWarehouse().getId(), requestedQuantity));
            }
        }
        List<Allocation> result = new ArrayList<>();
        int remaining = requestedQuantity;
        for (WarehouseStock stock : sorted) {
            int quantity = Math.min(remaining, stock.availableToReserve());
            if (quantity > 0) {
                result.add(new Allocation(stock.getWarehouse().getId(), quantity));
                remaining -= quantity;
            }
            if (remaining == 0) return List.copyOf(result);
        }
        throw new IllegalStateException("Insufficient stock across all warehouses");
    }
}
