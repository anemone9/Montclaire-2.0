package com.comp4348.store.paymentdispatch.service;
import com.comp4348.store.paymentdispatch.client.DeliveryCoClient;
import org.springframework.stereotype.Service;
@Service
public class DispatchService {
    private final DeliveryCoClient delivery;
    private final TaskCoordinator coordinator;
    public DispatchService(DeliveryCoClient delivery,TaskCoordinator coordinator) { this.delivery=delivery; this.coordinator=coordinator; }
    public void process(TaskCoordinator.Claim claim) { delivery.requestDelivery(claim.delivery()); coordinator.dispatched(claim); }
}
