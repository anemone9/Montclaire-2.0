package com.comp4348.store.paymentdispatch.service;

import com.comp4348.store.orderinitiation.domain.Order;
import com.comp4348.store.orderinitiation.service.OrderWorkflowService;
import org.springframework.stereotype.Service;

/**
 * B-facing adapter to Member A's shared, transactional inventory rules.
 * Converts a reservation into a permanent stock deduction once payment is
 * confirmed and delivery pickup is arranged (spec: "Finalise warehouse
 * stock levels once the order has been fully processed").
 */
@Service
public class StockFinalisationService {

    private final OrderWorkflowService workflow;

    public StockFinalisationService(OrderWorkflowService workflow) {
        this.workflow = workflow;
    }

    public void finalise(Order order) {
        workflow.confirmDispatch(order.getId());
    }
}
