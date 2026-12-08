package com.comp4348.store.orderinitiation.controller;

import com.comp4348.store.orderinitiation.service.OrderPlacementService;
import com.comp4348.store.orderinitiation.dto.OrderResponse;
import com.comp4348.store.orderinitiation.service.OrderQueryService;
import com.comp4348.store.auth.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import java.net.URI;

// Owner: Member A
@RestController
@RequestMapping("/api/orders")
public class OrderController {

    private final OrderPlacementService orderPlacementService;
    private final AuthService auth;
    private final OrderQueryService queries;

    public OrderController(OrderPlacementService orderPlacementService, AuthService auth, OrderQueryService queries) {
        this.orderPlacementService = orderPlacementService;
        this.auth = auth;
        this.queries = queries;
    }

    @PostMapping
    public ResponseEntity<OrderResponse> placeOrder(@Valid @RequestBody OrderPlacementService.PlaceOrderRequest request,
                                                   Authentication authentication) {
        var order = orderPlacementService.placeOrder(auth.currentUser(authentication), request);
        return ResponseEntity.created(URI.create("/api/orders/" + order.getId())).body(OrderResponse.from(order));
    }

    @GetMapping("/{id}")
    public OrderResponse getOrder(@PathVariable Long id, Authentication authentication) {
        return queries.findOwned(id, auth.currentUser(authentication).getId());
    }

    @GetMapping
    public OrderQueryService.OrderPage myOrders(@RequestParam(defaultValue = "0") int page,
                                               @RequestParam(defaultValue = "20") int size,
                                               Authentication authentication) {
        return queries.listOwned(auth.currentUser(authentication).getId(), page, size);
    }
}
