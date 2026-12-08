package com.comp4348.store.orderinitiation.service;

import com.comp4348.store.auth.AppUser;
import com.comp4348.store.auth.UserRepository;
import com.comp4348.store.common.exception.ResourceNotFoundException;
import com.comp4348.store.orderinitiation.domain.Order;
import com.comp4348.store.orderinitiation.domain.Product;
import com.comp4348.store.orderinitiation.domain.WarehouseStock;
import com.comp4348.store.orderinitiation.repository.OrderRepository;
import com.comp4348.store.orderinitiation.repository.ProductRepository;
import com.comp4348.store.orderinitiation.repository.WarehouseStockRepository;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.List;

/**
 * Owner: Member A.
 * Orchestrates: validate request -> match warehouse(s) via
 * WarehouseMatchingService -> reserve stock -> create Order in PLACED /
 * STOCK_RESERVED state -> hand off to B (payment) via whatever
 * synchronous/async mechanism the group settles on.
 */
@Service
public class OrderPlacementService {

    private static final Logger log = LoggerFactory.getLogger(OrderPlacementService.class);

    private final OrderRepository orderRepository;
    private final WarehouseMatchingService warehouseMatchingService;
    private final WarehouseStockRepository stockRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;

    public OrderPlacementService(OrderRepository orderRepository,
                                  WarehouseMatchingService warehouseMatchingService,
                                  WarehouseStockRepository stockRepository,
                                  ProductRepository productRepository, UserRepository userRepository) {
        this.orderRepository = orderRepository;
        this.warehouseMatchingService = warehouseMatchingService;
        this.stockRepository = stockRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
    }

    public record PlaceOrderRequest(@NotNull @Positive Long productId, @Positive int quantity,
                                    @NotBlank @Size(max = 500) String deliveryAddress) {
    }

    @Transactional
    public Order placeOrder(AppUser customer, PlaceOrderRequest request) {
        if (customer == null || customer.getId() == null || request == null
                || request.productId() == null || request.productId() <= 0 || request.quantity() <= 0) {
            throw new IllegalArgumentException("Valid customer, product and quantity are required");
        }
        AppUser managedCustomer = userRepository.findById(customer.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));
        if (managedCustomer.getBankAccountId() == null) {
            throw new IllegalStateException("Customer has no linked bank account");
        }
        Product product = productRepository.findById(request.productId())
                .orElseThrow(() -> new ResourceNotFoundException("Product not found"));
        BigDecimal total = product.getPrice().multiply(BigDecimal.valueOf(request.quantity()));
        if (total.precision() - total.scale() > 10) throw new IllegalArgumentException("Order total is too large");
        Order order = new Order(managedCustomer, total);
        order.setCheckoutDetails(request.deliveryAddress(), managedCustomer.getBankAccountId());
        List<WarehouseStock> stocks = stockRepository.findByProductIdForUpdate(product.getId());
        List<WarehouseMatchingService.Allocation> allocations = warehouseMatchingService.allocate(stocks, request.quantity());
        for (WarehouseMatchingService.Allocation allocation : allocations) {
            WarehouseStock stock = stocks.stream().filter(s -> s.getWarehouse().getId().equals(allocation.warehouseId()))
                    .findFirst().orElseThrow();
            stock.reserve(allocation.quantity());
            order.addItem(product, stock.getWarehouse(), allocation.quantity());
        }
        order.markStockReserved();
        orderRepository.saveAndFlush(order);
        log.info("Order {} PLACED -> STOCK_RESERVED, product={}, quantity={}, warehouses={}",
                order.getId(), product.getId(), request.quantity(), allocations.size());
        return order;
    }
}
