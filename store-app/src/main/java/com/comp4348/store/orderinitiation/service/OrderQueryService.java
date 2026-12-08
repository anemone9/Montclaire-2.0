package com.comp4348.store.orderinitiation.service;

import com.comp4348.store.common.exception.ResourceNotFoundException;
import com.comp4348.store.orderinitiation.dto.OrderResponse;
import com.comp4348.store.orderinitiation.repository.OrderRepository;
import com.comp4348.store.postdispatch.domain.Delivery;
import com.comp4348.store.postdispatch.domain.DeliveryStatus;
import com.comp4348.store.postdispatch.repository.DeliveryRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
@Transactional(readOnly = true)
public class OrderQueryService {
    private final OrderRepository orders;
    private final DeliveryRepository deliveries;
    public OrderQueryService(OrderRepository orders, DeliveryRepository deliveries) {
        this.orders = orders;
        this.deliveries = deliveries;
    }

    public OrderResponse findOwned(Long id, Long customerId) {
        var order = orders.findByIdAndCustomerId(id, customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
        DeliveryStatus deliveryStatus = deliveries.findByOrderId(id)
                .map(Delivery::getStatus).orElse(null);
        return OrderResponse.from(order, deliveryStatus);
    }

    public record OrderPage(List<OrderResponse> content, int page, int size, long totalElements, int totalPages) { }

    public OrderPage listOwned(Long customerId, int page, int size) {
        if (page < 0 || size < 1 || size > 100) throw new IllegalArgumentException("Page must be non-negative and size must be 1..100");
        var result = orders.findByCustomerIdOrderByCreatedAtDescIdDesc(customerId, PageRequest.of(page, size));
        return new OrderPage(result.getContent().stream().map(OrderResponse::from).toList(),
                page, size, result.getTotalElements(), result.getTotalPages());
    }
}
