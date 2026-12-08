package com.comp4348.store.postdispatch.service;
import com.comp4348.store.orderinitiation.domain.Order;
import com.comp4348.store.paymentdispatch.service.TaskCoordinator;
import org.springframework.stereotype.Service;
/** Internal adapter. Customer-facing calls must resolve ownership from the authenticated session. */
@Service
public class CancellationService {
    private final TaskCoordinator coordinator;
    public CancellationService(TaskCoordinator coordinator) { this.coordinator=coordinator; }
    public void cancel(Order order) { coordinator.cancel(order.getId(),order.getCustomer().getId()); }
}
