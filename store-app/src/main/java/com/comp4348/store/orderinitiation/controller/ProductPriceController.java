package com.comp4348.store.orderinitiation.controller;

import com.comp4348.store.orderinitiation.service.ProductPriceService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.math.BigDecimal;

@RestController
@RequestMapping("/api/admin/products")
public class ProductPriceController {
    private final ProductPriceService prices;
    public ProductPriceController(ProductPriceService prices) { this.prices = prices; }

    public record Price(@NotNull @DecimalMin("0.01") @Digits(integer=10, fraction=2) BigDecimal price) {}

    @PutMapping("/{id}/price")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@PathVariable long id, @Valid @RequestBody Price input) { prices.update(id, input.price()); }
}
