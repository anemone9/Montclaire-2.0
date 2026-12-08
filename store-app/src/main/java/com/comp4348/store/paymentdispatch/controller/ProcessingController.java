package com.comp4348.store.paymentdispatch.controller;
import com.comp4348.store.auth.AuthService;
import com.comp4348.store.orderinitiation.service.OrderQueryService;
import com.comp4348.store.paymentdispatch.service.TaskCoordinator;
import com.comp4348.store.paymentdispatch.repository.*;
import com.comp4348.store.paymentdispatch.domain.ProcessingTask;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.core.Authentication;
import java.util.Map;
@RestController @RequestMapping("/api/orders")
public class ProcessingController {
    private final AuthService auth;
    private final OrderQueryService orders;
    private final TaskCoordinator coordinator;
    private final ProcessingTaskRepository tasks;
    private final PaymentRepository payments;
    public ProcessingController(AuthService auth,OrderQueryService orders,TaskCoordinator coordinator,ProcessingTaskRepository tasks,PaymentRepository payments) {
        this.auth=auth; this.orders=orders; this.coordinator=coordinator; this.tasks=tasks; this.payments=payments;
    }
    @PostMapping("/{id}/cancel") public Object cancel(@PathVariable Long id,Authentication user) {
        Long customer=auth.currentUser(user).getId(); coordinator.cancel(id,customer); return orders.findOwned(id,customer);
    }
    @GetMapping("/{id}/processing") public Map<String,Object> status(@PathVariable Long id,Authentication user) {
        orders.findOwned(id,auth.currentUser(user).getId());
        Map<String,Object> result=new java.util.LinkedHashMap<>();
        ProcessingTask task=tasks.findById(id).orElse(null);
        result.put("orderId",id); result.put("task",task);
        result.put("paymentStatus",payments.findByOrderId(id).map(p->p.getStatus().name()).orElse("NOT_STARTED"));
        return result;
    }
}
