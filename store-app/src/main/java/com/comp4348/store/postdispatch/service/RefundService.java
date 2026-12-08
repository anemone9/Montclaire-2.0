package com.comp4348.store.postdispatch.service;
import com.comp4348.store.orderinitiation.domain.Order;
import com.comp4348.store.paymentdispatch.service.TaskCoordinator;
import org.springframework.stereotype.Service;
/** C-facing adapter: durable, asynchronous refund through B's idempotent Bank integration. */
@Service
public class RefundService {
    private final TaskCoordinator coordinator;
    public RefundService(TaskCoordinator coordinator) { this.coordinator=coordinator; }
    public void refund(Order order) { coordinator.enqueueRefund(order.getId()); }
}
